package com.github.kd_gaming1.skyblockenhancements.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class SkyblockIslandsTest {

    @Test
    void keysIgnoreCaseAndSpace() {
        assertEquals("garden", SkyblockIslands.keyOf(" Garden "));
        assertNull(SkyblockIslands.keyOf(" "));
    }

    @Test
    void unknownIslandsAreNamedAfterTheirKey() {
        assertEquals("New Island 2", SkyblockIslands.titleCase("new_island_2"));
        assertEquals("", SkyblockIslands.titleCase("_"));
    }

    @Test
    void everyKnownIslandHasAName() throws IOException {
        try (var in = new InputStreamReader(
                SkyblockIslands.class.getResourceAsStream("/assets/skyblock_enhancements/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            JsonObject lang = JsonParser.parseReader(in).getAsJsonObject();
            for (String island : SkyblockIslands.KNOWN) {
                assertTrue(lang.has("skyblock_enhancements.island." + island), island);
            }
        }
    }
}
