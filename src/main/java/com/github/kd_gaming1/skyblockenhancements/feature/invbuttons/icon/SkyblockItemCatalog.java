package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.FetchResult;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.StreamResult;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Version;
import com.github.kd_gaming1.skyblockenhancements.util.LegacyItemNames;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * Every SkyBlock item with what is needed to draw it, from Hypixel's public item list. Nothing is
 * loaded before {@link #ensureLoaded}, since saved buttons keep a copy of their own icon.
 *
 * <p>Use it on the client thread only. Files and downloads are handled in the background using
 * streaming JSON so the full Hypixel payload is never buffered into a DOM tree.
 */
public final class SkyblockItemCatalog {

    static final String FILE_NAME = "skyblock_items.json";
    static final long REFRESH_COOLDOWN_MILLIS = 30_000;

    private static final String URL = "https://api.hypixel.net/v2/resources/skyblock/items";
    private static final String UNKNOWN_ITEM = "minecraft:barrier";
    private static final String HEAD_MATERIAL = "SKULL_ITEM";
    /** Goes up when a field is added, so that older copies are replaced. They still work offline. */
    private static final int SAVED_FORMAT = 2;
    /** Hypixel's placeholders for colors, such as {@code %%green%%}. */
    private static final Pattern COLOR_PLACEHOLDER = Pattern.compile("%%\\w+%%");

    private static SkyblockItemCatalog instance;

    /** A lower {@code rarityRank} is a higher rarity. */
    public record Entry(String name, SkyblockIcon icon, SkyblockGroup group, int rarityRank) {}

    public enum Status {
        /** The list may already have the saved items. */
        LOADING,
        READY,
        /** {@link #refresh} found changes. */
        UPDATED,
        /** {@link #refresh} found none. */
        UP_TO_DATE,
        /** There may still be items from before. */
        FAILED
    }

    private record Loaded(List<Entry> items, Version version) {}

    private final Path file;
    private final Function<Version, FetchResult> download;
    private final boolean useStreamingHttp;
    private final Predicate<String> itemExists;
    private final Executor background;
    private final Executor clientThread;
    private final LongSupplier clock;

    private List<Entry> items = List.of();
    private Status status = Status.LOADING;
    private boolean started;
    private boolean checkedNetworkThisSession;
    private int loadGeneration;
    private long checkedAt;
    private long refreshAllowedAt;

    SkyblockItemCatalog(
            Path file,
            Function<Version, FetchResult> download,
            Predicate<String> itemExists,
            Executor background,
            Executor clientThread,
            LongSupplier clock) {
        this(file, download, false, itemExists, background, clientThread, clock);
    }

    private SkyblockItemCatalog(
            Path file,
            Function<Version, FetchResult> download,
            boolean useStreamingHttp,
            Predicate<String> itemExists,
            Executor background,
            Executor clientThread,
            LongSupplier clock) {
        this.file = file;
        this.download = download;
        this.useStreamingHttp = useStreamingHttp;
        this.itemExists = itemExists;
        this.background = background;
        this.clientThread = clientThread;
        this.clock = clock;
    }

    public static SkyblockItemCatalog get() {
        if (instance == null) {
            instance = new SkyblockItemCatalog(
                    FabricLoader.getInstance()
                            .getConfigDir()
                            .resolve(SkyblockEnhancements.MOD_ID)
                            .resolve("data")
                            .resolve(FILE_NAME),
                    null,
                    true,
                    SkyblockItemCatalog::isMinecraftItem,
                    CompletableFuture::runAsync,
                    Minecraft.getInstance(),
                    System::currentTimeMillis);
        }
        return instance;
    }

    /** Releases the in-memory catalog entries (if loaded) so idle gameplay keeps zero catalog RAM. */
    public static void releaseIfLoaded() {
        if (instance != null) {
            instance.releaseMemory();
        }
    }

    /** False if it is not even a valid id, so that one odd item does not make the whole list unreadable. */
    public static boolean isMinecraftItem(String id) {
        Identifier parsed = Identifier.tryParse(id);
        return parsed != null && BuiltInRegistries.ITEM.containsKey(parsed);
    }

    /** Sorted by name. A new list whenever something changed. */
    public List<Entry> items() {
        return items;
    }

    public Status status() {
        return status;
    }

    /** When the list was last known to be current, in milliseconds since 1970, or 0 if never. */
    public long checkedAt() {
        return checkedAt;
    }

    public boolean canRefresh() {
        return started && status != Status.LOADING && clock.getAsLong() >= refreshAllowedAt;
    }

    /** Loads the saved list and checks for a newer one, the first time this is called. */
    public void ensureLoaded() {
        if (!started) {
            started = true;
            status = Status.LOADING;
            int gen = ++loadGeneration;
            boolean skipNetwork = checkedNetworkThisSession;
            background.execute(() -> load(gen, skipNetwork));
        }
    }

    /** Drops the 6,000+ in-memory entries; reopening reloads fast from the local saved copy. */
    public void releaseMemory() {
        loadGeneration++;
        items = List.of();
        started = false;
        status = Status.LOADING;
    }

    /** Downloads the whole list again, even if nothing seems to have changed. */
    public void refresh() {
        if (!canRefresh()) {
            return;
        }
        status = Status.LOADING;
        int gen = loadGeneration;
        background.execute(() -> {
            Loaded loaded = downloadList(Version.NONE);
            clientThread.execute(() -> {
                if (gen != loadGeneration) {
                    return;
                }
                refreshAllowedAt = clock.getAsLong() + REFRESH_COOLDOWN_MILLIS;
                if (loaded == null) {
                    status = Status.FAILED;
                    return;
                }
                checkedNetworkThisSession = true;
                boolean changed = !loaded.items().equals(items);
                publish(loaded.items(), changed ? Status.UPDATED : Status.UP_TO_DATE);
            });
        });
    }

    private void load(int gen, boolean skipNetworkIfSaved) {
        Loaded saved = readSaved();
        if (saved != null) {
            long savedAt = lastChecked();
            clientThread.execute(() -> {
                if (gen != loadGeneration) {
                    return;
                }
                items = saved.items();
                if (checkedAt == 0) {
                    checkedAt = savedAt;
                }
            });
            if (skipNetworkIfSaved) {
                clientThread.execute(() -> {
                    if (gen != loadGeneration) {
                        return;
                    }
                    status = Status.READY;
                });
                return;
            }
        }
        Version version = saved != null ? saved.version() : Version.NONE;
        if (useStreamingHttp) {
            StreamResult<Loaded> result = HttpFetcher.getIfChangedStream(
                    URL, version, (reader, fetchedVersion) -> parseAndSaveStream(reader, fetchedVersion));
            if (saved != null && result != null && result.notModified()) {
                markChecked();
                clientThread.execute(() -> {
                    if (gen != loadGeneration) {
                        return;
                    }
                    checkedNetworkThisSession = true;
                    publish(saved.items(), Status.READY);
                });
                return;
            }
            Loaded loaded = result != null ? result.value() : null;
            finishLoad(gen, saved, loaded);
            return;
        }

        FetchResult result = fetch(version);
        if (saved != null && result != null && result.notModified()) {
            markChecked();
            clientThread.execute(() -> {
                if (gen != loadGeneration) {
                    return;
                }
                checkedNetworkThisSession = true;
                publish(saved.items(), Status.READY);
            });
            return;
        }
        Loaded loaded = parseAndSave(result);
        finishLoad(gen, saved, loaded);
    }

    private void finishLoad(int gen, Loaded saved, Loaded loaded) {
        clientThread.execute(() -> {
            if (gen != loadGeneration) {
                return;
            }
            if (loaded != null) {
                checkedNetworkThisSession = true;
                publish(loaded.items(), Status.READY);
            } else {
                status = saved != null ? Status.READY : Status.FAILED;
            }
        });
    }

    private void publish(List<Entry> current, Status newStatus) {
        if (!current.equals(items)) {
            items = current;
        }
        checkedAt = clock.getAsLong();
        status = newStatus;
    }

    // ── Background ─────────────────────────────────────────────────────────────

    private Loaded downloadList(Version saved) {
        if (useStreamingHttp) {
            StreamResult<Loaded> result = HttpFetcher.getIfChangedStream(
                    URL, saved, (reader, fetchedVersion) -> parseAndSaveStream(reader, fetchedVersion));
            return result != null ? result.value() : null;
        }
        return parseAndSave(fetch(saved));
    }

    private FetchResult fetch(Version saved) {
        try {
            return download.apply(saved);
        } catch (RuntimeException e) {
            SkyblockEnhancements.LOGGER.warn("Could not download the SkyBlock item list", e);
            return null;
        }
    }

    /** Null if there is nothing usable, in which case the saved list stays as it is. */
    private Loaded parseAndSave(FetchResult result) {
        if (result == null || result.body() == null) {
            return null;
        }
        try {
            return parseAndSaveStream(new StringReader(result.body()), result.version());
        } catch (IOException | RuntimeException e) {
            SkyblockEnhancements.LOGGER.warn("Hypixel's SkyBlock item list could not be read", e);
            return null;
        }
    }

    /**
     * Parses Hypixel's JSON directly from {@code reader} while streaming the stripped copy to a
     * temp file, replacing {@link #file} atomically only after parsing succeeds. The items are
     * still returned if they cannot be saved.
     */
    private Loaded parseAndSaveStream(Reader reader, Version version) throws IOException {
        SavedCopy copy = new SavedCopy(file);
        try {
            List<Entry> parsed;
            try (JsonWriter out = new JsonWriter(copy)) {
                out.beginObject();
                out.name("format").value(SAVED_FORMAT);
                writeIfNotNull(out, "etag", version.etag());
                writeIfNotNull(out, "last_modified", version.lastModified());
                out.name("items");
                out.beginArray();
                parsed = parseStream(reader, itemExists, out).items();
                out.endArray();
                out.endObject();
            }
            copy.moveIntoPlace();
            return new Loaded(parsed, version);
        } finally {
            copy.deleteTemp();
        }
    }

    /**
     * Writes to a temp file beside the target. Never throws: after the first problem it ignores everything,
     * so that a full disk or a read-only folder does not stop the download that is written to it.
     */
    private static final class SavedCopy extends Writer {
        private final Path target;
        private Path temp;
        /** Null if there was a problem. */
        private Writer out;

        SavedCopy(Path target) {
            this.target = target;
            try {
                Path folder = target.toAbsolutePath().getParent();
                Files.createDirectories(folder);
                temp = Files.createTempFile(folder, target.getFileName() + ".", ".tmp");
                out = Files.newBufferedWriter(temp, StandardCharsets.UTF_8);
            } catch (IOException e) {
                fail(e);
            }
        }

        private void fail(IOException e) {
            SkyblockEnhancements.LOGGER.warn("Could not save the SkyBlock item list", e);
            Writer failed = out;
            out = null;
            if (failed != null) {
                try {
                    failed.close();
                } catch (IOException ignored) {
                    // Already reported.
                }
            }
        }

        @Override
        public void write(char[] buffer, int offset, int length) {
            if (out != null) {
                try {
                    out.write(buffer, offset, length);
                } catch (IOException e) {
                    fail(e);
                }
            }
        }

        @Override
        public void write(String text, int offset, int length) {
            if (out != null) {
                try {
                    out.write(text, offset, length);
                } catch (IOException e) {
                    fail(e);
                }
            }
        }

        @Override
        public void write(int c) {
            if (out != null) {
                try {
                    out.write(c);
                } catch (IOException e) {
                    fail(e);
                }
            }
        }

        @Override
        public void flush() {
            if (out != null) {
                try {
                    out.flush();
                } catch (IOException e) {
                    fail(e);
                }
            }
        }

        @Override
        public void close() {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException e) {
                    fail(e);
                }
            }
        }

        /** Call this after closing it. */
        void moveIntoPlace() {
            if (out != null) {
                try {
                    AtomicFiles.moveIntoPlace(temp, target);
                    temp = null;
                } catch (IOException e) {
                    fail(e);
                }
            }
        }

        void deleteTemp() {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException e) {
                    SkyblockEnhancements.LOGGER.debug("Could not delete {}", temp, e);
                }
            }
        }
    }

    private Loaded readSaved() {
        if (!Files.exists(file)) {
            return null;
        }
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return parseStream(reader, itemExists, null);
        } catch (IOException | RuntimeException e) {
            SkyblockEnhancements.LOGGER.warn("The saved SkyBlock item list could not be read", e);
            return null;
        }
    }

    /** The time of the file is when it was last known to be current. */
    private long lastChecked() {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            return 0;
        }
    }

    private void markChecked() {
        try {
            Files.setLastModifiedTime(file, FileTime.fromMillis(clock.getAsLong()));
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.debug("Could not change the time of {}", file, e);
        }
    }

    // ── Parsing ────────────────────────────────────────────────────────────────

    /**
     * Reads Hypixel's list, or the saved copy of it, directly from a {@link JsonReader}.
     * When {@code saveItemsOut} is non-null, writes the stripped item objects into the open array.
     */
    private static Loaded parseStream(
            Reader source, Predicate<String> itemExists, JsonWriter saveItemsOut) throws IOException {
        List<Entry> entries = new ArrayList<>(6_000);
        Set<String> unknown = new TreeSet<>();
        Map<String, String> itemIdPool = HashMap.newHashMap(256);
        int format = 0;
        String etag = null;
        String lastModified = null;
        boolean sawItems = false;

        try (JsonReader in = new JsonReader(source)) {
            in.beginObject();
            while (in.hasNext()) {
                String topKey = in.nextName();
                switch (topKey) {
                    case "format" -> format = nextIntOrZero(in);
                    case "etag" -> etag = nextStringOrNull(in);
                    case "last_modified" -> lastModified = nextStringOrNull(in);
                    case "items" -> {
                        sawItems = true;
                        in.beginArray();
                        while (in.hasNext()) {
                            if (in.peek() == JsonToken.BEGIN_OBJECT) {
                                Entry entry = readItemObject(in, itemExists, unknown, itemIdPool, saveItemsOut);
                                if (entry != null) {
                                    entries.add(entry);
                                }
                            } else {
                                in.skipValue();
                            }
                        }
                        in.endArray();
                    }
                    default -> in.skipValue();
                }
            }
            in.endObject();
        }

        if (!sawItems || entries.isEmpty()) {
            throw new IllegalArgumentException("No items");
        }
        if (!unknown.isEmpty()) {
            SkyblockEnhancements.LOGGER.warn("SkyBlock items with an unknown material: {}", unknown);
        }
        entries.sort(Comparator.comparing((Entry entry) -> entry.name().toLowerCase(Locale.ROOT))
                .thenComparing(entry -> entry.icon().skyblockId()));
        Version version = format == SAVED_FORMAT ? new Version(etag, lastModified) : Version.NONE;
        return new Loaded(List.copyOf(entries), version);
    }

    private static Entry readItemObject(
            JsonReader in,
            Predicate<String> itemExists,
            Set<String> unknown,
            Map<String, String> itemIdPool,
            JsonWriter saveOut) throws IOException {
        String id = null;
        String name = null;
        String material = null;
        int durability = 0;
        boolean hasDurability = false;
        String color = null;
        boolean glowing = false;
        boolean hasGlowing = false;
        String itemModel = null;
        String category = null;
        String tier = null;
        String generator = null;
        boolean hasGenerator = false;
        String furniture = null;
        boolean hasFurniture = false;
        String skinValue = null;

        in.beginObject();
        while (in.hasNext()) {
            String key = in.nextName();
            switch (key) {
                case "id" -> id = nextStringOrNull(in);
                case "name" -> name = nextStringOrNull(in);
                case "material" -> material = nextStringOrNull(in);
                case "durability" -> {
                    if (in.peek() == JsonToken.NUMBER) {
                        durability = nextIntOrZero(in);
                        hasDurability = true;
                    } else {
                        in.skipValue();
                    }
                }
                case "color" -> color = nextStringOrNull(in);
                case "glowing" -> {
                    if (in.peek() == JsonToken.BOOLEAN) {
                        glowing = in.nextBoolean();
                        hasGlowing = true;
                    } else {
                        in.skipValue();
                    }
                }
                case "item_model" -> itemModel = nextStringOrNull(in);
                case "category" -> category = nextStringOrNull(in);
                case "tier" -> tier = nextStringOrNull(in);
                case "generator" -> {
                    hasGenerator = true;
                    generator = nextStringOrNull(in);
                }
                case "furniture" -> {
                    hasFurniture = true;
                    furniture = nextStringOrNull(in);
                }
                case "skin" -> skinValue = readSkinValue(in);
                default -> in.skipValue();
            }
        }
        in.endObject();

        String headTexture = HEAD_MATERIAL.equals(material) ? skinValue : null;

        if (saveOut != null) {
            saveOut.beginObject();
            writeIfNotNull(saveOut, "id", id);
            writeIfNotNull(saveOut, "name", name);
            writeIfNotNull(saveOut, "material", material);
            if (hasDurability) {
                saveOut.name("durability").value(durability);
            }
            writeIfNotNull(saveOut, "color", color);
            if (hasGlowing) {
                saveOut.name("glowing").value(glowing);
            }
            writeIfNotNull(saveOut, "item_model", itemModel);
            writeIfNotNull(saveOut, "category", category);
            writeIfNotNull(saveOut, "tier", tier);
            if (hasGenerator) {
                if (generator != null) {
                    saveOut.name("generator").value(generator);
                } else {
                    saveOut.name("generator").value(true);
                }
            }
            if (hasFurniture) {
                if (furniture != null) {
                    saveOut.name("furniture").value(furniture);
                } else {
                    saveOut.name("furniture").value(true);
                }
            }
            if (headTexture != null) {
                saveOut.name("skin").beginObject().name("value").value(headTexture).endObject();
            }
            saveOut.endObject();
        }

        return buildEntry(
                id,
                material,
                durability,
                name,
                itemModel,
                headTexture,
                color,
                glowing,
                category,
                tier,
                hasGenerator,
                hasFurniture,
                itemExists,
                unknown,
                itemIdPool);
    }

    private static String readSkinValue(JsonReader in) throws IOException {
        if (in.peek() != JsonToken.BEGIN_OBJECT) {
            in.skipValue();
            return null;
        }
        String value = null;
        in.beginObject();
        while (in.hasNext()) {
            if ("value".equals(in.nextName())) {
                value = nextStringOrNull(in);
            } else {
                in.skipValue();
            }
        }
        in.endObject();
        return value;
    }

    private static String nextStringOrNull(JsonReader in) throws IOException {
        JsonToken token = in.peek();
        if (token == JsonToken.STRING || token == JsonToken.NUMBER) {
            return in.nextString();
        }
        if (token == JsonToken.BOOLEAN) { // nextString() throws for these.
            return String.valueOf(in.nextBoolean());
        }
        in.skipValue();
        return null;
    }

    /** Also takes fractions and numbers that are too large, which {@link JsonReader#nextInt} throws for. */
    private static int nextIntOrZero(JsonReader in) throws IOException {
        if (in.peek() == JsonToken.NUMBER) {
            return (int) Double.parseDouble(in.nextString());
        }
        in.skipValue();
        return 0;
    }

    private static void writeIfNotNull(JsonWriter out, String name, String value) throws IOException {
        if (value != null) {
            out.name(name).value(value);
        }
    }

    /**
     * Reads Hypixel's list, or the saved copy of it. Items that cannot be read are left out.
     *
     * @throws RuntimeException if there are no items at all
     */
    static List<Entry> parse(JsonObject json, Predicate<String> itemExists) {
        List<Entry> entries = new ArrayList<>();
        Set<String> unknown = new TreeSet<>();
        Map<String, String> itemIdPool = HashMap.newHashMap(256);
        for (JsonElement element : json.getAsJsonArray("items")) {
            Entry entry = element instanceof JsonObject item
                    ? parseItem(item, itemExists, unknown, itemIdPool)
                    : null;
            if (entry != null) {
                entries.add(entry);
            }
        }
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("No items");
        }
        if (!unknown.isEmpty()) {
            SkyblockEnhancements.LOGGER.warn("SkyBlock items with an unknown material: {}", unknown);
        }
        entries.sort(Comparator.comparing((Entry entry) -> entry.name().toLowerCase(Locale.ROOT))
                .thenComparing(entry -> entry.icon().skyblockId()));
        return List.copyOf(entries);
    }

    private static Entry parseItem(
            JsonObject item,
            Predicate<String> itemExists,
            Set<String> unknown,
            Map<String, String> itemIdPool) {
        String material = string(item, "material");
        return buildEntry(
                string(item, "id"),
                material,
                integer(item, "durability"),
                string(item, "name"),
                string(item, "item_model"),
                headTexture(item, material),
                string(item, "color"),
                item.get("glowing") instanceof JsonPrimitive glowing && glowing.getAsBoolean(),
                string(item, "category"),
                string(item, "tier"),
                item.has("generator"),
                item.has("furniture"),
                itemExists,
                unknown,
                itemIdPool);
    }

    private static Entry buildEntry(
            String id,
            String material,
            int durability,
            String rawName,
            String itemModel,
            String headTexture,
            String rawColor,
            boolean glowing,
            String category,
            String tier,
            boolean hasGenerator,
            boolean hasFurniture,
            Predicate<String> itemExists,
            Set<String> unknown,
            Map<String, String> itemIdPool) {
        if (id == null || material == null) {
            return null;
        }
        String rawItemId = LegacyItemNames.toItemId(material, durability);
        String itemId = itemIdPool.get(rawItemId);
        if (itemId == null) {
            if (!itemExists.test(rawItemId)) {
                unknown.add(material);
                itemId = UNKNOWN_ITEM;
            } else {
                itemId = rawItemId;
            }
            itemIdPool.put(rawItemId, itemId);
        } else if (UNKNOWN_ITEM.equals(itemId) && !UNKNOWN_ITEM.equals(rawItemId)) {
            unknown.add(material);
        }
        String name = cleanName(rawName);
        if (name.isEmpty()) {
            name = id;
        }
        SkyblockIcon icon = new SkyblockIcon(
                id,
                itemId,
                itemModel,
                null,
                headTexture,
                parseColor(rawColor),
                glowing);
        SkyblockGroup group = SkyblockGroup.of(id, category, tier, hasGenerator, hasFurniture);
        return new Entry(
                name, icon, group, SkyblockGroup.rarityRank(tier));
    }

    private static String cleanName(String raw) {
        String stripped = TextUtil.stripColorCodes(raw);
        if (stripped.indexOf("%%") >= 0) {
            stripped = COLOR_PLACEHOLDER.matcher(stripped).replaceAll("");
        }
        return stripped.strip();
    }

    /** A few items that are not heads have a texture as well, which the game does not use. */
    private static String headTexture(JsonObject item, String material) {
        return HEAD_MATERIAL.equals(material) && item.get("skin") instanceof JsonObject skin
                ? string(skin, "value")
                : null;
    }

    /** From {@code "139,0,0"}, or null if it is not a color. Zero-allocation parsing. */
    static Integer parseColor(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        int len = raw.length();
        int idx = 0;
        int color = 0;
        for (int part = 0; part < 3; part++) {
            while (idx < len && Character.isWhitespace(raw.charAt(idx))) {
                idx++;
            }
            boolean neg = false;
            if (idx < len && (raw.charAt(idx) == '-' || raw.charAt(idx) == '+')) {
                neg = raw.charAt(idx) == '-';
                idx++;
            }
            int digitsStart = idx;
            int val = 0;
            while (idx < len) {
                char c = raw.charAt(idx);
                if (c < '0' || c > '9') {
                    break;
                }
                if (val < 1_000_000) {
                    val = val * 10 + (c - '0');
                }
                idx++;
            }
            if (idx == digitsStart) {
                return null;
            }
            while (idx < len && Character.isWhitespace(raw.charAt(idx))) {
                idx++;
            }
            if (part < 2) {
                if (idx >= len || raw.charAt(idx) != ',') {
                    return null;
                }
                idx++;
            } else if (idx != len) {
                return null;
            }
            int signed = neg ? -val : val;
            color = (color << 8) | Math.clamp(signed, 0, 255);
        }
        return color;
    }

    private static String string(JsonObject json, String key) {
        return json.get(key) instanceof JsonPrimitive value ? value.getAsString() : null;
    }

    private static int integer(JsonObject json, String key) {
        return json.get(key) instanceof JsonPrimitive value && value.isNumber() ? value.getAsInt() : 0;
    }
}
