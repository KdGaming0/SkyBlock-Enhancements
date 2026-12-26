package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.IconSpec;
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
 */
record ImportedIcons(Predicate<String> itemExists, Function<String, SkyblockIcon> skyblockItem) {

    private static final String NAMESPACE = "minecraft:";
    private static final String HEAD_PREFIX = "skull:";
    private static final String NEU_PICTURE_PREFIX = "extra:";
    private static final String MOD_PICTURE_PREFIX = "inventorybuttons:textures/icons/custom/";

    private static final Pattern TEXTURE_HASH = Pattern.compile("[0-9a-fA-F]{16,128}");
    /** Such as {@code INK_SACK-4}, where the number tells variants of an item apart. */
    private static final Pattern VARIANT = Pattern.compile("(.+)[-:;](\\d{1,5})");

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
     * {@code replaced} is true if it does not look like it did in the other mod, and {@code maybeSkyblock} if
     * that could be because the list of SkyBlock items is not loaded.
     */
    record Icon(IconSpec spec, boolean replaced, boolean maybeSkyblock) {
        Icon(IconSpec spec, boolean replaced) {
            this(spec, replaced, false);
        }
    }

    private static final Icon UNKNOWN = new Icon(new VanillaIcon("minecraft:barrier"), true);
    private static final Icon UNKNOWN_ITEM = new Icon(UNKNOWN.spec(), true, true);

    Icon find(String raw) {
        String name = raw != null ? raw.strip() : "";
        if (name.startsWith(HEAD_PREFIX)) {
            return head(name.substring(HEAD_PREFIX.length()));
        }
        String picture = pictureName(name);
        if (picture != null) {
            String item = PICTURES.get(picture);
            return item != null ? new Icon(new VanillaIcon(NAMESPACE + item), true) : UNKNOWN;
        }
        return item(name);
    }

    private static Icon head(String hash) {
        if (!TEXTURE_HASH.matcher(hash).matches()) {
            return UNKNOWN;
        }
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
        int components = name.indexOf('[');
        boolean hasComponents = components >= 0;
        if (hasComponents) {
            name = name.substring(0, components);
        }
        name = name.strip();
        // NEU's names are in capitals and from before 1.13, where some meant another item than today.
        boolean legacy = !name.equals(name.toLowerCase(Locale.ROOT));
        if (name.regionMatches(true, 0, NAMESPACE, 0, NAMESPACE.length())) {
            name = name.substring(NAMESPACE.length());
        }
        if (name.isBlank()) {
            return UNKNOWN;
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
        String id = hasVariant
                ? LegacyItemNames.toItemId(variant.group(1), Integer.parseInt(variant.group(2)))
                : LegacyItemNames.toItemId(upper, 0);
        return isItem(id) ? new Icon(new VanillaIcon(id), hasComponents) : UNKNOWN_ITEM;
    }

    private boolean isItem(String id) {
        return !id.equals("minecraft:air") && itemExists.test(id);
    }
}
