package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.network.chat.Component;

/**
 * Groups of SkyBlock items in the icon picker. Hypixel only gives about half of the items a category,
 * so some are recognized by something else, and the rest ends up in the last two.
 */
public enum SkyblockGroup {
    WEAPONS("SWORD", "LONGSWORD", "BOW", "GAUNTLET", "WAND", "ARROW", "ARROW_POISON", "DEPLOYABLE"),
    ARMOR("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "CARNIVAL_MASK"),
    EQUIPMENT("BELT", "NECKLACE", "CLOAK", "GLOVES", "BRACELET"),
    ACCESSORIES("ACCESSORY"),
    TOOLS("AXE", "PICKAXE", "DRILL", "SPADE", "SHEARS", "FARMING_TOOL", "VACUUM", "WATERING_CAN", "CHISEL", "GARDEN_CHIP"),
    FISHING_HUNTING("FISHING_ROD", "FISHING_ROD_PART", "FISHING_NET", "BAIT", "LASSO", "TRAP", "SALT"),
    PETS("PET", "PET_ITEM", "CAPSULE"),
    UPGRADES("REFORGE_STONE", "ABILITY_SCROLL"),
    MINIONS,
    STORAGE("SACK"),
    TRAVEL("PORTAL", "TRAVEL_SCROLL", "DUNGEON_PASS"),
    COSMETICS_FURNITURE("COSMETIC", "MEMENTO"),
    MATERIALS_OTHER,
    BLOCKS_BASIC;

    /** From the highest rarity to the lowest. */
    private static final List<String> TIERS = List.of(
            "VERY_SPECIAL", "SPECIAL", "SUPREME", "MYTHIC", "LEGENDARY", "EPIC", "RARE", "UNCOMMON", "COMMON");

    private static final Map<String, SkyblockGroup> BY_CATEGORY = new HashMap<>();

    static {
        for (SkyblockGroup group : values()) {
            for (String category : group.categories) {
                BY_CATEGORY.put(category, group);
            }
        }
    }

    private final String[] categories;
    private final IconEntry.Group heading = new IconEntry.Group(
            name(), Component.translatable(
                    "skyblock_enhancements.invbuttons.icon_group." + name().toLowerCase(Locale.ROOT)));

    SkyblockGroup(String... categories) {
        this.categories = categories;
    }

    public IconEntry.Group heading() {
        return heading;
    }

    public static List<IconEntry.Group> headings() {
        return List.of(values()).stream().map(SkyblockGroup::heading).toList();
    }

    /** {@code category} and {@code tier} are null if Hypixel does not give one. */
    static SkyblockGroup of(String id, String category, String tier, boolean isMinion, boolean isFurniture) {
        if (isMinion || id.startsWith("GENERATOR_UPGRADE_")) {
            return MINIONS;
        }
        if (id.endsWith("_BACKPACK")) {
            return STORAGE;
        }
        if (isFurniture) {
            return COSMETICS_FURNITURE;
        }
        SkyblockGroup group = category != null ? BY_CATEGORY.get(category) : null;
        if (group != null) {
            return group;
        }
        // Items that are the same as in vanilla have no rarity.
        return tier == null ? BLOCKS_BASIC : MATERIALS_OTHER;
    }

    /** For sorting with the highest rarity first, and items without a known one last. */
    static int rarityRank(String tier) {
        int index = tier != null ? TIERS.indexOf(tier) : -1;
        return index >= 0 ? index : TIERS.size();
    }
}
