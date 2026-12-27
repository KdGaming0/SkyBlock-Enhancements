package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class ConversionMessageTest {

    private static final String PREFIX = "skyblock_enhancements.invbuttons.converted.";

    private static List<String> keys(Component message) {
        List<String> keys = new ArrayList<>();
        for (Component part : message.getSiblings()) {
            if (part.getContents() instanceof TranslatableContents text) {
                keys.add(text.getKey().substring(PREFIX.length()));
            }
        }
        return keys;
    }

    @Test
    void saysWhatHappenedAndWhatToDo() {
        assertEquals(
                List.of("title", "remove_mod.on", "open.on"),
                keys(ConversionMessage.build(true, true)));
        assertEquals(List.of("title.mod_removed", "open.off"), keys(ConversionMessage.build(false, false)));
        assertEquals(
                new ClickEvent.RunCommand("/sbe buttons"),
                ConversionMessage.build(true, false).getSiblings().getLast().getStyle().getClickEvent());
    }

    @Test
    void everyTextExists() throws IOException {
        JsonObject lang;
        try (var reader = new InputStreamReader(
                getClass().getResourceAsStream("/assets/skyblock_enhancements/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(reader).getAsJsonObject();
        }
        for (boolean on : new boolean[] {true, false}) {
            for (String key : keys(ConversionMessage.build(on, true))) {
                assertTrue(lang.has(PREFIX + key), key);
            }
        }
        assertTrue(lang.has(PREFIX + "title.mod_removed"));
        assertTrue(lang.has(PREFIX + "open.tip"));
    }
}
