package com.github.kd_gaming1.skyblockenhancements.util;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.util.datafix.fixes.ItemStackTheFlatteningFix;

/**
 * Turns the item names of Hypixel's API into current item ids. They are Bukkit's names from before
 * Minecraft 1.13, with a number that tells variants of the same item apart.
 */
public final class LegacyItemNames {

    private static final String NAMESPACE = "minecraft:";

    /**
     * Names that Minecraft's own upgrade does not know, because Bukkit's differ from the ids Minecraft
     * used itself, with the id from before 1.13 if there are variants and otherwise the current one.
     */
    private static final Map<String, String> RENAMED = new HashMap<>();

    static {
        // Variants
        rename("CLAY_BRICK", "brick");
        rename("HARD_CLAY", "hardened_clay");
        rename("INK_SACK", "dye");
        rename("LEAVES_2", "leaves2");
        rename("LOG_2", "log2");
        rename("LONG_GRASS", "tallgrass");
        rename("RAW_FISH", "fish");
        rename("RED_ROSE", "red_flower");
        rename("SKULL_ITEM", "skull");
        rename("SMOOTH_BRICK", "stonebrick");
        rename("STAINED_CLAY", "stained_hardened_clay");
        rename("STEP", "stone_slab");
        rename("WOOD", "planks");
        rename("WOOD_STEP", "wooden_slab");

        // These ids exist too, but belong to something else.
        rename("BRICK", "bricks");
        rename("MAP", "filled_map");
        rename("MELON", "melon_slice");
        rename("MONSTER_EGG", "pig_spawn_egg");
        rename("BED", "red_bed"); // The only color there was.

        rename("BIRCH_WOOD_STAIRS", "birch_stairs");
        rename("BOOK_AND_QUILL", "writable_book");
        rename("CARROT_STICK", "carrot_on_a_stick");
        rename("COBBLE_WALL", "cobblestone_wall");
        rename("COMMAND", "command_block");
        rename("DIODE", "repeater");
        rename("EMPTY_MAP", "map");
        rename("ENCHANTMENT_TABLE", "enchanting_table");
        rename("ENDER_PORTAL_FRAME", "end_portal_frame");
        rename("ENDER_STONE", "end_stone");
        rename("EXPLOSIVE_MINECART", "tnt_minecart");
        rename("EXP_BOTTLE", "experience_bottle");
        rename("EYE_OF_ENDER", "ender_eye");
        rename("FIREWORK", "firework_rocket");
        rename("GOLD_PLATE", "light_weighted_pressure_plate");
        rename("GOLD_RECORD", "music_disc_13");
        rename("GREEN_RECORD", "music_disc_cat");
        rename("GRILLED_PORK", "cooked_porkchop");
        rename("HUGE_MUSHROOM_1", "brown_mushroom_block");
        rename("HUGE_MUSHROOM_2", "red_mushroom_block");
        rename("IRON_FENCE", "iron_bars");
        rename("IRON_PLATE", "heavy_weighted_pressure_plate");
        rename("JUNGLE_WOOD_STAIRS", "jungle_stairs");
        rename("LEASH", "lead");
        rename("MELON_BLOCK", "melon");
        rename("MOB_SPAWNER", "spawner");
        rename("MUSHROOM_SOUP", "mushroom_stew");
        rename("MYCEL", "mycelium");
        rename("NETHER_BRICK_ITEM", "netherbrick");
        rename("NETHER_FENCE", "nether_brick_fence");
        rename("NETHER_STALK", "nether_wart");
        rename("PISTON_BASE", "piston");
        rename("PISTON_STICKY_BASE", "sticky_piston");
        rename("PORK", "porkchop");
        rename("POWERED_MINECART", "furnace_minecart");
        rename("RAILS", "rail");
        rename("RAW_BEEF", "beef");
        rename("RAW_CHICKEN", "chicken");
        rename("RECORD_3", "music_disc_blocks");
        rename("RECORD_4", "music_disc_chirp");
        rename("RECORD_5", "music_disc_far");
        rename("RECORD_6", "music_disc_mall");
        rename("RECORD_7", "music_disc_mellohi");
        rename("RECORD_8", "music_disc_stal");
        rename("RECORD_9", "music_disc_strad");
        rename("RECORD_10", "music_disc_ward");
        rename("RECORD_12", "music_disc_wait");
        rename("REDSTONE_COMPARATOR", "comparator");
        rename("REDSTONE_LAMP_OFF", "redstone_lamp");
        rename("REDSTONE_TORCH_ON", "redstone_torch");
        rename("SEEDS", "wheat_seeds");
        rename("SIGN", "oak_sign");
        rename("SMOOTH_STAIRS", "stone_brick_stairs");
        rename("SNOW_BALL", "snowball");
        rename("SPECKLED_MELON", "glistering_melon_slice");
        rename("SPRUCE_WOOD_STAIRS", "spruce_stairs");
        rename("STONE_PLATE", "stone_pressure_plate");
        rename("STORAGE_MINECART", "chest_minecart");
        rename("SULPHUR", "gunpowder");
        rename("THIN_GLASS", "glass_pane");
        rename("TRAP_DOOR", "oak_trapdoor");
        rename("WATCH", "clock");
        rename("WATER_LILY", "lily_pad");
        rename("WOOD_BUTTON", "oak_button");
        rename("WOOD_DOOR", "oak_door");
        rename("WOOD_PLATE", "oak_pressure_plate");
        rename("WOOD_STAIRS", "oak_stairs");
        rename("WORKBENCH", "crafting_table");
    }

    private LegacyItemNames() {}

    private static void rename(String material, String id) {
        RENAMED.put(material, id);
    }

    /** The current id, such as {@code minecraft:granite} for {@code STONE} and 1. It may not exist. */
    public static String toItemId(String material, int variant) {
        String name = RENAMED.get(material);
        String id = NAMESPACE + (name != null ? name : toMinecraftName(material));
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
            name = name.substring(0, name.length() - "_item".length());
        }
        if (name.endsWith("_barding")) {
            name = name.replace("_barding", "_horse_armor");
        } else if (name.endsWith("_spade")) {
            name = name.replace("_spade", "_shovel");
        }
        if (isEquipment(name)) {
            if (name.startsWith("gold_")) {
                name = "golden_" + name.substring("gold_".length());
            } else if (name.startsWith("wood_")) {
                name = "wooden_" + name.substring("wood_".length());
            }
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
