package com.github.kd_gaming1.skyblockenhancements.util;

import java.util.Locale;
import net.minecraft.util.datafix.fixes.ItemStackTheFlatteningFix;

/**
 * Turns the item names of Hypixel's API into current item ids. They are Bukkit's names from before
 * Minecraft 1.13, with a number that tells variants of the same item apart.
 */
public final class LegacyItemNames {

    private static final String NAMESPACE = "minecraft:";

    private LegacyItemNames() {}

    /**
     * Names that Minecraft's own upgrade does not know, because Bukkit's differ from the ids Minecraft
     * used itself, with the id from before 1.13 if there are variants and otherwise the current one.
     */
    private static String renamed(String material) {
        return switch (material) {
            // Variants
            case "CLAY_BRICK" -> "minecraft:brick";
            case "HARD_CLAY" -> "minecraft:hardened_clay";
            case "INK_SACK" -> "minecraft:dye";
            case "LEAVES_2" -> "minecraft:leaves2";
            case "LOG_2" -> "minecraft:log2";
            case "LONG_GRASS" -> "minecraft:tallgrass";
            case "RAW_FISH" -> "minecraft:fish";
            case "RED_ROSE" -> "minecraft:red_flower";
            case "SKULL_ITEM" -> "minecraft:skull";
            case "SMOOTH_BRICK" -> "minecraft:stonebrick";
            case "STAINED_CLAY" -> "minecraft:stained_hardened_clay";
            case "STEP" -> "minecraft:stone_slab";
            case "WOOD" -> "minecraft:planks";
            case "WOOD_STEP" -> "minecraft:wooden_slab";

            // These ids exist too, but belong to something else.
            case "BRICK" -> "minecraft:bricks";
            case "MAP" -> "minecraft:filled_map";
            case "MELON" -> "minecraft:melon_slice";
            case "MONSTER_EGG" -> "minecraft:pig_spawn_egg";
            case "BED" -> "minecraft:red_bed"; // The only color there was.

            case "BIRCH_WOOD_STAIRS" -> "minecraft:birch_stairs";
            case "BOOK_AND_QUILL" -> "minecraft:writable_book";
            case "CARROT_STICK" -> "minecraft:carrot_on_a_stick";
            case "COBBLE_WALL" -> "minecraft:cobblestone_wall";
            case "COMMAND" -> "minecraft:command_block";
            case "DIODE" -> "minecraft:repeater";
            case "EMPTY_MAP" -> "minecraft:map";
            case "ENCHANTMENT_TABLE" -> "minecraft:enchanting_table";
            case "ENDER_PORTAL_FRAME" -> "minecraft:end_portal_frame";
            case "ENDER_STONE" -> "minecraft:end_stone";
            case "EXPLOSIVE_MINECART" -> "minecraft:tnt_minecart";
            case "EXP_BOTTLE" -> "minecraft:experience_bottle";
            case "EYE_OF_ENDER" -> "minecraft:ender_eye";
            case "FIREWORK" -> "minecraft:firework_rocket";
            case "GOLD_PLATE" -> "minecraft:light_weighted_pressure_plate";
            case "GOLD_RECORD" -> "minecraft:music_disc_13";
            case "GREEN_RECORD" -> "minecraft:music_disc_cat";
            case "GRILLED_PORK" -> "minecraft:cooked_porkchop";
            case "HUGE_MUSHROOM_1" -> "minecraft:brown_mushroom_block";
            case "HUGE_MUSHROOM_2" -> "minecraft:red_mushroom_block";
            case "IRON_FENCE" -> "minecraft:iron_bars";
            case "IRON_PLATE" -> "minecraft:heavy_weighted_pressure_plate";
            case "JUNGLE_WOOD_STAIRS" -> "minecraft:jungle_stairs";
            case "LEASH" -> "minecraft:lead";
            case "MELON_BLOCK" -> "minecraft:melon";
            case "MOB_SPAWNER" -> "minecraft:spawner";
            case "MUSHROOM_SOUP" -> "minecraft:mushroom_stew";
            case "MYCEL" -> "minecraft:mycelium";
            case "NETHER_BRICK_ITEM" -> "minecraft:netherbrick";
            case "NETHER_FENCE" -> "minecraft:nether_brick_fence";
            case "NETHER_STALK" -> "minecraft:nether_wart";
            case "PISTON_BASE" -> "minecraft:piston";
            case "PISTON_STICKY_BASE" -> "minecraft:sticky_piston";
            case "PORK" -> "minecraft:porkchop";
            case "POWERED_MINECART" -> "minecraft:furnace_minecart";
            case "RAILS" -> "minecraft:rail";
            case "RAW_BEEF" -> "minecraft:beef";
            case "RAW_CHICKEN" -> "minecraft:chicken";
            case "RECORD_3" -> "minecraft:music_disc_blocks";
            case "RECORD_4" -> "minecraft:music_disc_chirp";
            case "RECORD_5" -> "minecraft:music_disc_far";
            case "RECORD_6" -> "minecraft:music_disc_mall";
            case "RECORD_7" -> "minecraft:music_disc_mellohi";
            case "RECORD_8" -> "minecraft:music_disc_stal";
            case "RECORD_9" -> "minecraft:music_disc_strad";
            case "RECORD_10" -> "minecraft:music_disc_ward";
            case "RECORD_12" -> "minecraft:music_disc_wait";
            case "REDSTONE_COMPARATOR" -> "minecraft:comparator";
            case "REDSTONE_LAMP_OFF" -> "minecraft:redstone_lamp";
            case "REDSTONE_TORCH_ON" -> "minecraft:redstone_torch";
            case "SEEDS" -> "minecraft:wheat_seeds";
            case "SIGN" -> "minecraft:oak_sign";
            case "SMOOTH_STAIRS" -> "minecraft:stone_brick_stairs";
            case "SNOW_BALL" -> "minecraft:snowball";
            case "SPECKLED_MELON" -> "minecraft:glistering_melon_slice";
            case "SPRUCE_WOOD_STAIRS" -> "minecraft:spruce_stairs";
            case "STONE_PLATE" -> "minecraft:stone_pressure_plate";
            case "STORAGE_MINECART" -> "minecraft:chest_minecart";
            case "SULPHUR" -> "minecraft:gunpowder";
            case "THIN_GLASS" -> "minecraft:glass_pane";
            case "TRAP_DOOR" -> "minecraft:oak_trapdoor";
            case "WATCH" -> "minecraft:clock";
            case "WATER_LILY" -> "minecraft:lily_pad";
            case "WOOD_BUTTON" -> "minecraft:oak_button";
            case "WOOD_DOOR" -> "minecraft:oak_door";
            case "WOOD_PLATE" -> "minecraft:oak_pressure_plate";
            case "WOOD_STAIRS" -> "minecraft:oak_stairs";
            case "WORKBENCH" -> "minecraft:crafting_table";
            default -> null;
        };
    }

    /** The current id, such as {@code minecraft:granite} for {@code STONE} and 1. It may not exist. */
    public static String toItemId(String material, int variant) {
        String id = renamed(material);
        if (id == null) {
            id = NAMESPACE + toMinecraftName(material);
        }
        return upgradeId(id, variant);
    }

    /** The current id of one that Minecraft itself used before 1.13, such as {@code minecraft:skull} and 3. */
    public static String upgradeId(String id, int variant) {
        String upgraded = ItemStackTheFlatteningFix.updateItem(id, variant);
        return upgraded != null ? withLaterName(upgraded) : id;
    }

    /** The upgrade ends at 1.13, and a few of the items it knows got another name after that. */
    private static String withLaterName(String id) {
        return switch (id) {
            case "minecraft:rose_red" -> "minecraft:red_dye";
            case "minecraft:cactus_green" -> "minecraft:green_dye";
            case "minecraft:dandelion_yellow" -> "minecraft:yellow_dye";
            case "minecraft:clownfish" -> "minecraft:tropical_fish";
            case "minecraft:grass" -> "minecraft:short_grass";
            default -> id;
        };
    }

    /** Follows the patterns in which Bukkit's names differ, such as {@code GOLD_SPADE}. */
    private static String toMinecraftName(String material) {
        String name = material.toLowerCase(Locale.ROOT);
        if (name.endsWith("_item")) {
            name = name.substring(0, name.length() - 5);
        }
        if (name.endsWith("_barding")) {
            name = name.substring(0, name.length() - 8) + "_horse_armor";
        } else if (name.endsWith("_spade")) {
            name = name.substring(0, name.length() - 6) + "_shovel";
        }
        if (name.startsWith("gold_")) {
            if (isEquipment(name)) {
                name = "golden_" + name.substring(5);
            }
        } else if (name.startsWith("wood_") && isEquipment(name)) {
            name = "wooden_" + name.substring(5);
        }
        return name;
    }

    private static boolean isEquipment(String name) {
        return switch (name.substring(name.lastIndexOf('_') + 1)) {
            case "sword", "axe", "pickaxe", "shovel", "hoe", "helmet", "chestplate", "leggings", "boots", "armor" -> true;
            default -> false;
        };
    }
}
