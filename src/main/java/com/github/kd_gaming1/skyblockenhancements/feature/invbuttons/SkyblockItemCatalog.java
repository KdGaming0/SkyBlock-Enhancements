package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.FetchResult;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Version;
import com.github.kd_gaming1.skyblockenhancements.util.LegacyItemNames;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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
 * <p>Use it on the client thread only. Files and downloads are handled in the background.
 */
final class SkyblockItemCatalog {

    static final String FILE_NAME = "skyblock_items.json";
    static final long REFRESH_COOLDOWN_MILLIS = 30_000;

    private static final String URL = "https://api.hypixel.net/v2/resources/skyblock/items";
    private static final String UNKNOWN_ITEM = "minecraft:barrier";
    private static final String HEAD_MATERIAL = "SKULL_ITEM";
    /** The fields that are kept in the saved copy, which is otherwise the same as Hypixel's list. */
    private static final List<String> SAVED_FIELDS =
            List.of(
                    "id", "name", "material", "durability", "color", "glowing", "item_model", "category", "tier",
                    "generator", "furniture");
    /** Goes up when a field is added, so that older copies are replaced. They still work offline. */
    private static final int SAVED_FORMAT = 2;
    /** Hypixel's placeholders for colors, such as {@code %%green%%}. */
    private static final Pattern COLOR_PLACEHOLDER = Pattern.compile("%%\\w+%%");

    private static SkyblockItemCatalog instance;

    /** {@code searchText} is lowercase. A lower {@code rarityRank} is a higher rarity. */
    record Entry(String name, String searchText, SkyblockIcon icon, SkyblockGroup group, int rarityRank) {}

    enum Status {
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
    private final Predicate<String> itemExists;
    private final Executor background;
    private final Executor clientThread;
    private final LongSupplier clock;

    private List<Entry> items = List.of();
    private Status status = Status.LOADING;
    private boolean started;
    private long checkedAt;
    private long refreshAllowedAt;

    SkyblockItemCatalog(
            Path file,
            Function<Version, FetchResult> download,
            Predicate<String> itemExists,
            Executor background,
            Executor clientThread,
            LongSupplier clock) {
        this.file = file;
        this.download = download;
        this.itemExists = itemExists;
        this.background = background;
        this.clientThread = clientThread;
        this.clock = clock;
    }

    static SkyblockItemCatalog get() {
        if (instance == null) {
            instance = new SkyblockItemCatalog(
                    FabricLoader.getInstance()
                            .getConfigDir()
                            .resolve(SkyblockEnhancements.MOD_ID)
                            .resolve("data")
                            .resolve(FILE_NAME),
                    saved -> HttpFetcher.getIfChanged(URL, saved),
                    SkyblockItemCatalog::isMinecraftItem,
                    CompletableFuture::runAsync,
                    Minecraft.getInstance(),
                    System::currentTimeMillis);
        }
        return instance;
    }

    /** False if it is not even a valid id, so that one odd item does not make the whole list unreadable. */
    static boolean isMinecraftItem(String id) {
        Identifier parsed = Identifier.tryParse(id);
        return parsed != null && BuiltInRegistries.ITEM.containsKey(parsed);
    }

    /** Sorted by name. A new list whenever something changed. */
    List<Entry> items() {
        return items;
    }

    Status status() {
        return status;
    }

    /** When the list was last known to be current, in milliseconds since 1970, or 0 if never. */
    long checkedAt() {
        return checkedAt;
    }

    boolean canRefresh() {
        return started && status != Status.LOADING && clock.getAsLong() >= refreshAllowedAt;
    }

    /** Loads the saved list and checks for a newer one, the first time this is called. */
    void ensureLoaded() {
        if (!started) {
            started = true;
            background.execute(this::load);
        }
    }

    /** Downloads the whole list again, even if nothing seems to have changed. */
    void refresh() {
        if (!canRefresh()) {
            return;
        }
        status = Status.LOADING;
        background.execute(() -> {
            Loaded loaded = downloadList(Version.NONE);
            clientThread.execute(() -> {
                refreshAllowedAt = clock.getAsLong() + REFRESH_COOLDOWN_MILLIS;
                if (loaded == null) {
                    status = Status.FAILED;
                    return;
                }
                boolean changed = !loaded.items().equals(items);
                publish(loaded.items(), changed ? Status.UPDATED : Status.UP_TO_DATE);
            });
        });
    }

    private void load() {
        Loaded saved = readSaved();
        if (saved != null) {
            long savedAt = lastChecked();
            clientThread.execute(() -> {
                items = saved.items();
                checkedAt = savedAt;
            });
        }
        FetchResult result = fetch(saved != null ? saved.version() : Version.NONE);
        if (saved != null && result != null && result.notModified()) {
            markChecked();
            clientThread.execute(() -> publish(saved.items(), Status.READY));
            return;
        }
        Loaded loaded = parseAndSave(result);
        clientThread.execute(() -> {
            if (loaded != null) {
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
            JsonObject json = JsonParser.parseString(result.body()).getAsJsonObject();
            List<Entry> parsed = parse(json, itemExists);
            save(json, result.version());
            return new Loaded(parsed, result.version());
        } catch (RuntimeException e) {
            SkyblockEnhancements.LOGGER.warn("Hypixel's SkyBlock item list could not be read", e);
            return null;
        }
    }

    private Loaded readSaved() {
        if (!Files.exists(file)) {
            return null;
        }
        try {
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            Version version = integer(json, "format") == SAVED_FORMAT
                    ? new Version(string(json, "etag"), string(json, "last_modified"))
                    : Version.NONE;
            return new Loaded(parse(json, itemExists), version);
        } catch (IOException | RuntimeException e) {
            SkyblockEnhancements.LOGGER.warn("The saved SkyBlock item list could not be read", e);
            return null;
        }
    }

    private void save(JsonObject json, Version version) {
        JsonObject saved = new JsonObject();
        saved.addProperty("format", SAVED_FORMAT);
        saved.addProperty("etag", version.etag());
        saved.addProperty("last_modified", version.lastModified());
        JsonArray savedItems = new JsonArray();
        for (JsonElement element : json.getAsJsonArray("items")) {
            if (element instanceof JsonObject item) {
                savedItems.add(withSavedFields(item));
            }
        }
        saved.add("items", savedItems);
        try {
            AtomicFiles.writeString(file, saved.toString());
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.warn("Could not save the SkyBlock item list", e);
        }
    }

    private static JsonObject withSavedFields(JsonObject item) {
        JsonObject saved = new JsonObject();
        for (String field : SAVED_FIELDS) {
            if (item.has(field)) {
                saved.add(field, item.get(field));
            }
        }
        String texture = headTexture(item);
        if (texture != null) {
            JsonObject skin = new JsonObject();
            skin.addProperty("value", texture);
            saved.add("skin", skin);
        }
        return saved;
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
     * Reads Hypixel's list, or the saved copy of it. Items that cannot be read are left out.
     *
     * @throws RuntimeException if there are no items at all
     */
    static List<Entry> parse(JsonObject json, Predicate<String> itemExists) {
        List<Entry> entries = new ArrayList<>();
        Set<String> unknown = new TreeSet<>();
        for (JsonElement element : json.getAsJsonArray("items")) {
            Entry entry = element instanceof JsonObject item ? parseItem(item, itemExists, unknown) : null;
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

    private static Entry parseItem(JsonObject item, Predicate<String> itemExists, Set<String> unknown) {
        String id = string(item, "id");
        String material = string(item, "material");
        if (id == null || material == null) {
            return null;
        }
        String itemId = LegacyItemNames.toItemId(material, integer(item, "durability"));
        if (!itemExists.test(itemId)) {
            unknown.add(material);
            itemId = UNKNOWN_ITEM;
        }
        String name = cleanName(string(item, "name"));
        if (name.isEmpty()) {
            name = id;
        }
        SkyblockIcon icon = new SkyblockIcon(
                id,
                itemId,
                string(item, "item_model"),
                null,
                headTexture(item),
                parseColor(string(item, "color")),
                item.get("glowing") instanceof JsonPrimitive glowing && glowing.getAsBoolean());
        String tier = string(item, "tier");
        SkyblockGroup group =
                SkyblockGroup.of(id, string(item, "category"), tier, item.has("generator"), item.has("furniture"));
        return new Entry(
                name, (name + " " + id).toLowerCase(Locale.ROOT), icon, group, SkyblockGroup.rarityRank(tier));
    }

    private static String cleanName(String raw) {
        return COLOR_PLACEHOLDER.matcher(TextUtil.stripColorCodes(raw)).replaceAll("").strip();
    }

    /** A few items that are not heads have a texture as well, which the game does not use. */
    private static String headTexture(JsonObject item) {
        return HEAD_MATERIAL.equals(string(item, "material")) && item.get("skin") instanceof JsonObject skin
                ? string(skin, "value")
                : null;
    }

    /** From {@code "139,0,0"}, or null if it is not a color. */
    static Integer parseColor(String raw) {
        String[] parts = raw != null ? raw.split(",") : new String[0];
        if (parts.length != 3) {
            return null;
        }
        int color = 0;
        for (String part : parts) {
            try {
                color = color << 8 | Math.clamp(Integer.parseInt(part.strip()), 0, 255);
            } catch (NumberFormatException e) {
                return null;
            }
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
