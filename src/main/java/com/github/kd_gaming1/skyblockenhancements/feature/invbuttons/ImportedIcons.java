package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.IconSpec;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.MissingIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.SkullIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.VanillaIcon;
import com.github.kd_gaming1.skyblockenhancements.util.LegacyItemNames;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the icon names of other button mods into icons.
 *
 * @param itemExists whether there is a Minecraft item with this id
 * @param skyblockItem the icon of a SkyBlock item, or null if there is none or the list is not loaded
 * @param neuItem the icon for a name that only NEU and Firmament have, or null if it was not looked up
 * @param itemText the icon of an item with components as in {@code /give}, or null if it cannot be read
 */
record ImportedIcons(
        Predicate<String> itemExists,
        Function<String, SkyblockIcon> skyblockItem,
        Function<String, Icon> neuItem,
        Function<String, Icon> itemText) {

    /** Without anything that has to be downloaded or needs the game. */
    ImportedIcons(Predicate<String> itemExists, Function<String, SkyblockIcon> skyblockItem) {
        this(itemExists, skyblockItem, _ -> null, _ -> null);
    }

    private static final String NAMESPACE = "minecraft:";
    private static final String HEAD_PREFIX = "skull:";
    private static final String NEU_PICTURE_PREFIX = "extra:";
    private static final String MOD_PICTURE_PREFIX = "inventorybuttons:textures/icons/custom/";

    /**
     * Also in a link, or as a file such as {@code firmskyblock:textures/placedskull/<hash>.png}. Resource packs
     * for Firmament name the pictures of heads like that, and the game can load the same head by its hash.
     */
    private static final Pattern TEXTURE_HASH = Pattern.compile("(?:.*/)?([0-9a-fA-F]{16,128})(?:\\.png)?");
    /** Longer names are not kept. */
    private static final int MAX_MISSING_NAME = 256;
    /** Such as {@code INK_SACK-4}, where the number tells variants of an item apart. */
    private static final Pattern VARIANT = Pattern.compile("(.+)[-:;](\\d{1,5})");

    /** How many items there are, at the end of a {@code /give} command. */
    private static final Pattern COUNT = Pattern.compile("\\s+\\d+$");

    /** Something similar for the pictures that NEU and Inventory Buttons come with, which are not copied. */
    private static final Map<String, String> PICTURES = Map.ofEntries(
            Map.entry("accessory", "amethyst_shard"),
            Map.entry("accessory_gold", "gold_ingot"),
            Map.entry("armor", "iron_chestplate"),
            Map.entry("armor_gold", "golden_chestplate"),
            Map.entry("baubles", "iron_nugget"),
            Map.entry("baubles_gold", "gold_nugget"),
            Map.entry("cross", "red_dye"),
            Map.entry("green_check", "lime_dye"),
            Map.entry("pet", "cat_spawn_egg"),
            Map.entry("pet_gold", "ocelot_spawn_egg"),
            Map.entry("question", "book"),
            Map.entry("recipe", "knowledge_book"),
            Map.entry("search", "spyglass"),
            Map.entry("settings", "comparator"),
            Map.entry("skyblock_menu", "nether_star"),
            Map.entry("white_check", "white_dye"));

    /**
     * {@code replaced} is true if it does not look like it did in the other mod. {@code unknownItem} is the
     * name of the item in capitals if it could be a SkyBlock item that is not loaded yet, and otherwise null.
     */
    record Icon(IconSpec spec, boolean replaced, String unknownItem) {
        Icon(IconSpec spec, boolean replaced) {
            this(spec, replaced, null);
        }
    }

    Icon find(String raw) {
        String name = raw != null ? raw.strip() : "";
        if (name.startsWith(HEAD_PREFIX)) {
            return head(name);
        }
        String picture = pictureName(name);
        if (picture != null) {
            String item = PICTURES.get(picture);
            return item != null ? new Icon(new VanillaIcon(NAMESPACE + item), true) : missing(name, null);
        }
        return item(name);
    }

    /** The icon for a name that was not found when it was imported. Newer versions of this mod may know it. */
    static IconSpec savedMissing(String name) {
        return name.startsWith(HEAD_PREFIX) ? head(name).spec() : missing(name, null).spec();
    }

    private static Icon missing(String name, String unknownItem) {
        IconSpec spec = name.isEmpty() || name.length() > MAX_MISSING_NAME
                ? new VanillaIcon("minecraft:barrier")
                : new MissingIcon(name);
        return new Icon(spec, true, unknownItem);
    }

    private static Icon head(String name) {
        Matcher texture = TEXTURE_HASH.matcher(name.substring(HEAD_PREFIX.length()));
        if (!texture.matches()) {
            return missing(name, null);
        }
        String hash = texture.group(1);
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
        return new Icon(
                new SkullIcon(Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8))), false);
    }

    private static String pictureName(String name) {
        if (name.startsWith(NEU_PICTURE_PREFIX)) {
            return name.substring(NEU_PICTURE_PREFIX.length());
        }
        return name.startsWith(MOD_PICTURE_PREFIX)
                ? name.substring(MOD_PICTURE_PREFIX.length()).replace(".png", "")
                : null;
    }

    private Icon item(String raw) {
        String name = raw;
        if (name.startsWith("/give ") || name.startsWith("give ")) { // Firmament accepts the whole command.
            String[] parts = name.split(" ", 3);
            name = parts.length == 3 ? parts[2] : "";
        }
        int components = componentsStart(name);
        boolean hasComponents = components >= 0;
        if (hasComponents) {
            Icon icon = itemText.apply(name.strip());
            if (icon != null) {
                return icon;
            }
            name = name.substring(0, components);
        }
        name = COUNT.matcher(name.strip()).replaceFirst("");
        // NEU's names are in capitals and from before 1.13, where some meant another item than today.
        boolean legacy = !name.equals(name.toLowerCase(Locale.ROOT));
        if (name.regionMatches(true, 0, NAMESPACE, 0, NAMESPACE.length())) {
            name = name.substring(NAMESPACE.length());
        }
        if (name.isBlank()) {
            return missing(raw, null);
        }
        if (!legacy && isItem(NAMESPACE + name)) {
            return new Icon(new VanillaIcon(NAMESPACE + name), hasComponents);
        }
        if (!legacy && isItem(name)) { // An item of another mod.
            return new Icon(new VanillaIcon(name), hasComponents);
        }
        String upper = name.toUpperCase(Locale.ROOT);
        Matcher variant = VARIANT.matcher(upper);
        boolean hasVariant = variant.matches();
        SkyblockIcon skyblock = skyblockItem.apply(hasVariant ? variant.group(1) + ":" + variant.group(2) : upper);
        if (skyblock != null) {
            return new Icon(skyblock, hasComponents);
        }
        Icon neu = neuItem.apply(upper);
        if (neu != null) {
            return new Icon(neu.spec(), neu.replaced() || hasComponents);
        }
        if (upper.indexOf(';') >= 0) { // NEU's pets and books, where RABBIT;4 is not the food.
            return missing(raw, upper);
        }
        String id = hasVariant
                ? LegacyItemNames.toItemId(variant.group(1), Integer.parseInt(variant.group(2)))
                : LegacyItemNames.toItemId(upper, 0);
        return isItem(id) ? new Icon(new VanillaIcon(id), hasComponents) : missing(raw, upper);
    }

    /** Where the components start, or the data in curly brackets that items had before 1.20.5, or -1. */
    private static int componentsStart(String name) {
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '[' || c == '{') {
                return i;
            }
        }
        return -1;
    }

    private boolean isItem(String id) {
        return !id.equals("minecraft:air") && itemExists.test(id);
    }
}
