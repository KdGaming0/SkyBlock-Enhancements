package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ImportedIcons.Icon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonJson;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Downloads;
import com.github.kd_gaming1.skyblockenhancements.util.LegacyItemNames;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

/**
 * Icons of the items that are in NEU's item list but not in Hypixel's, such as pets, enchanted books, NPCs
 * and mobs. Firmament uses that list too. Each item is a file of its own, so only those that are needed are
 * downloaded.
 *
 * <p>Use it on the client thread only.
 */
public final class NeuItemIcons {

    private static final String URL =
            "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/items/%s.json";
    /** The names come from share codes, and end up in a link. */
    private static final Pattern NAME = Pattern.compile("[A-Z0-9_;-]{1,100}");
    /** Nothing can be imported before the icons are there. */
    private static final Duration LIMIT = Duration.ofSeconds(20);

    // From the item's data in the format of Minecraft 1.8, which the game cannot read anymore.
    private static final Pattern TEXTURE = Pattern.compile("[{,]Value:\"([A-Za-z0-9+/=]+)\"");
    private static final Pattern MODEL = Pattern.compile("[{,]ItemModel:\"([a-z0-9_.:/-]+)\"");
    private static final Pattern COLOR = Pattern.compile("[{,]color:(\\d{1,8})[,}]");
    private static final Pattern GLINT = Pattern.compile("[{,]ench:\\[");
    private static final Pattern POTION_EFFECTS = Pattern.compile("[{,]CustomPotionEffects:\\[[^]]");

    private record Lookup(Map<String, Icon> icons, Set<String> failed) {}

    private final Function<Collection<String>, Downloads> download;
    private final Predicate<String> itemExists;
    private final Executor background;
    private final Executor clientThread;

    private final Map<String, Icon> icons = new HashMap<>();
    private final Set<String> requested = new HashSet<>();
    /** Those of {@link #requested} that could not be downloaded, although they may exist. */
    private final Set<String> failed = new HashSet<>();
    private int startedLookups;
    private int finishedLookups;

    NeuItemIcons(
            Function<Collection<String>, Downloads> download,
            Predicate<String> itemExists,
            Executor background,
            Executor clientThread) {
        this.download = download;
        this.itemExists = itemExists;
        this.background = background;
        this.clientThread = clientThread;
    }

    public static NeuItemIcons create() {
        return new NeuItemIcons(
                urls -> HttpFetcher.getAll(urls, LIMIT),
                SkyblockItemCatalog::isMinecraftItem,
                CompletableFuture::runAsync,
                Minecraft.getInstance());
    }

    /** Null if there is none, or it was not looked up yet. */
    public Icon get(String name) {
        return icons.get(fileName(name));
    }

    public boolean isLoading() {
        return startedLookups != finishedLookups;
    }

    /** Goes up when there may be new icons. */
    public int finishedLookups() {
        return finishedLookups;
    }

    public boolean hasFailed(Collection<String> names) {
        return !failed.isEmpty() && names.stream().map(NeuItemIcons::fileName).anyMatch(failed::contains);
    }

    /** Lets {@link #lookUp} try those again that could not be downloaded. */
    public void forgetFailed() {
        requested.removeAll(failed);
        failed.clear();
    }

    /** Each name is only looked up once, unless {@link #forgetFailed} is called. */
    public void lookUp(Collection<String> names) {
        List<String> missing = names.stream()
                .map(NeuItemIcons::fileName)
                .filter(name -> NAME.matcher(name).matches())
                .filter(requested::add)
                .sorted()
                .toList();
        if (missing.isEmpty()) {
            return;
        }
        startedLookups++;
        background.execute(() -> {
            Lookup lookup = load(missing);
            clientThread.execute(() -> {
                icons.putAll(lookup.icons());
                failed.addAll(lookup.failed());
                finishedLookups++;
            });
        });
    }

    private Lookup load(List<String> names) {
        Downloads files;
        try {
            files = download.apply(names.stream().map(NeuItemIcons::url).toList());
        } catch (RuntimeException e) {
            SkyblockEnhancements.LOGGER.warn("Could not look up icons in NEU's item list", e);
            return new Lookup(Map.of(), Set.copyOf(names));
        }
        Map<String, Icon> found = new HashMap<>();
        Set<String> notDownloaded = new HashSet<>();
        List<String> unknown = new ArrayList<>();
        for (String name : names) {
            String url = url(name);
            String file = files.bodies().get(url);
            Icon icon = file != null ? parse(name, file, itemExists) : null;
            if (icon != null) {
                found.put(name, icon);
            } else if (files.failed().contains(url)) {
                notDownloaded.add(name);
            } else {
                unknown.add(name);
            }
        }
        if (!unknown.isEmpty()) {
            SkyblockEnhancements.LOGGER.info("No icons in NEU's item list for {}", unknown);
        }
        return new Lookup(found, notDownloaded);
    }

    /** NEU writes {@code INK_SACK-4} for what Hypixel calls {@code INK_SACK:4}. */
    private static String fileName(String name) {
        return name.replace(':', '-');
    }

    private static String url(String name) {
        return URL.formatted(URLEncoder.encode(name, StandardCharsets.UTF_8));
    }

    /** Null if it is not an item that can be drawn. */
    static Icon parse(String name, String file, Predicate<String> itemExists) {
        try {
            JsonObject json = JsonParser.parseString(file).getAsJsonObject();
            String data = ButtonJson.getString(json, "nbttag", "");
            String oldId = ButtonJson.getString(json, "itemid", "");
            int damage = ButtonJson.getInt(json, "damage", 0);
            String itemId = LegacyItemNames.upgradeId(oldId, damage);
            String model = find(MODEL, data);
            if (model != null && itemExists.test(model)) { // A normal item, which may be newer than 1.8.
                itemId = model;
                model = null;
            }
            if (!itemExists.test(itemId)) {
                return null;
            }
            String texture = find(TEXTURE, data);
            String headTexture = texture != null ? HeadTexture.parse(texture) : null;
            String color = find(COLOR, data);
            // An icon has no potion color, which is in the damage or the effects.
            boolean losesPotion = oldId.equals("minecraft:potion")
                    && (damage != 0 || POTION_EFFECTS.matcher(data).find());
            boolean losesTexture = texture != null && headTexture == null;
            SkyblockIcon icon = new SkyblockIcon(
                    name,
                    itemId,
                    model,
                    null,
                    headTexture,
                    color != null ? Integer.valueOf(color) : null,
                    GLINT.matcher(data).find());
            return new Icon(icon, losesPotion || losesTexture);
        } catch (RuntimeException e) {
            SkyblockEnhancements.LOGGER.warn("Could not read {} from NEU's item list", name, e);
            return null;
        }
    }

    private static String find(Pattern pattern, String data) {
        Matcher matcher = pattern.matcher(data);
        return matcher.find() ? matcher.group(1) : null;
    }
}
