package com.github.kd_gaming1.skyblockenhancements.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LegacyItemNamesTest {

    /** Every item in the game has a model definition with its id as the name. */
    private static boolean exists(String itemId) {
        String path = "/assets/minecraft/items/" + itemId.substring("minecraft:".length()) + ".json";
        return LegacyItemNamesTest.class.getResource(path) != null;
    }

    @Test
    void everyMaterialHypixelUsesExists() throws Exception {
        List<String> missing = new ArrayList<>();
        int checked = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                LegacyItemNamesTest.class.getResourceAsStream("/skyblock_materials.txt"), StandardCharsets.UTF_8))) {
            for (String line : reader.lines().filter(line -> !line.startsWith("#")).toList()) {
                String[] parts = line.split(" ");
                for (int i = 1; i < parts.length; i++) {
                    String id = LegacyItemNames.toItemId(parts[0], Integer.parseInt(parts[i]));
                    checked++;
                    if (!exists(id)) {
                        missing.add(parts[0] + ":" + parts[i] + " -> " + id);
                    }
                }
            }
        }
        assertTrue(checked > 0);
        assertEquals(List.of(), missing);
    }

    /** Names that would otherwise turn into an item that exists, but is the wrong one. */
    @ParameterizedTest
    @CsvSource({
        "BRICK, 0, bricks",
        "CLAY_BRICK, 0, brick",
        "MELON, 0, melon_slice",
        "MELON_BLOCK, 0, melon",
        "MAP, 0, filled_map",
        "EMPTY_MAP, 0, map",
        "NETHER_BRICK, 0, nether_bricks",
        "NETHER_BRICK_ITEM, 0, nether_brick",
        "MONSTER_EGG, 0, pig_spawn_egg",
        "BED, 0, red_bed",
        "GRASS, 0, grass_block",
        "BANNER, 15, white_banner",
        "INK_SACK, 4, lapis_lazuli",
        "INK_SACK, 1, red_dye",
        "SKULL_ITEM, 3, player_head",
        "GOLDEN_APPLE, 1, enchanted_golden_apple",
        "STONE, 1, granite",
        "GOLD_BARDING, 0, golden_horse_armor"
    })
    void picksTheRightItem(String material, int variant, String expected) {
        assertEquals("minecraft:" + expected, LegacyItemNames.toItemId(material, variant));
    }

    @Test
    void newMaterialsKeepTheirName() {
        assertEquals("minecraft:copper_sword", LegacyItemNames.toItemId("COPPER_SWORD", 0));
        assertEquals("minecraft:not_a_thing", LegacyItemNames.toItemId("NOT_A_THING", 7));
    }
}
