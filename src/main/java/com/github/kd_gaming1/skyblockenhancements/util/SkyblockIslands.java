package com.github.kd_gaming1.skyblockenhancements.util;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** SkyBlock islands by the key Hypixel's location updates give as the mode, such as {@code garden}. */
public final class SkyblockIslands {

    /** In the order to list them. Hypixel can add others, which work the same but have no name here. */
    public static final List<String> KNOWN = List.of(
            "dynamic",
            "hub",
            "garden",
            "farming_1",
            "foraging_1",
            "foraging_2",
            "fishing_1",
            "combat_1",
            "combat_3",
            "crimson_isle",
            "mining_1",
            "mining_2",
            "mining_3",
            "crystal_hollows",
            "mineshaft",
            "winter",
            "dungeon_hub",
            "dungeon",
            "kuudra",
            "rift",
            "dark_auction");

    private SkyblockIslands() {}

    /** The key for a mode, or null if it is empty. */
    public static String keyOf(String mode) {
        String key = mode.strip().toLowerCase(Locale.ROOT);
        return key.isEmpty() ? null : key;
    }

    public static Component name(String island) {
        return Component.translatableWithFallback("skyblock_enhancements.island." + island, titleCase(island));
    }

    /** {@code new_island} becomes "New Island". */
    static String titleCase(String island) {
        StringBuilder out = new StringBuilder(island.length());
        for (String word : island.split("_")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word, 1, word.length());
        }
        return out.toString();
    }
}
