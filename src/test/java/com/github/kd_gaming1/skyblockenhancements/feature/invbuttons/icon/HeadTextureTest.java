package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class HeadTextureTest {

    private static String encode(String json) {
        return Base64.getEncoder().encodeToString(json.getBytes());
    }

    private static String texture(String url) {
        return encode("{\"textures\":{\"SKIN\":{\"url\":\"" + url + "\"}}}");
    }

    @Test
    void acceptsTexturesFromMinecraft() {
        String valid = texture("http://textures.minecraft.net/texture/3ac16b07d3017d159be7ab31185d8490");
        assertEquals(valid, HeadTexture.parse(valid));
        assertEquals(valid, HeadTexture.parse("  " + valid.substring(0, 20) + "\n" + valid.substring(20) + " "));
    }

    @Test
    void acceptsWhatWebsitesOffer() {
        String hash = "3ac16b07d3017d159be7ab31185d84903ac16b07d3017d159be7ab31185d8490";
        String link = "http://textures.minecraft.net/texture/" + hash;
        String expected = texture(link);
        for (String raw : new String[] {
            hash, " " + hash + " ", link, "https" + link.substring(4), link.substring(7),
            "/give @p minecraft:player_head[profile={properties:[{name:\"textures\",value:\"" + expected + "\"}]}] 1",
            "{\"textures\":{\"SKIN\":{\"url\":\"" + link + "\"}}}"
        }) {
            assertEquals(expected, HeadTexture.parse(raw), raw);
        }
    }

    @Test
    void rejectsEverythingElse() {
        for (String raw : new String[] {
            "", "   ", "hello", "not base64!", encode("text"), encode("[]"), encode("{}"), encode("{\"textures\":[]}"),
            encode("{\"textures\":{\"SKIN\":{\"url\":5}}}"),
            texture("http://example.com/texture/3ac16b07"),
            texture("http://textures.minecraft.net.example.com/texture/3ac16b07"),
            texture("http://textures.minecraft.net/texture/../x"),
            "http://example.com/texture/" + "3ac16b07".repeat(8),
            "http://eviltextures.minecraft.net/texture/" + "3ac16b07".repeat(8),
            "3ac16b07", "3ac16b07".repeat(20),
            "A".repeat(HeadTexture.MAX_LENGTH + 1)
        }) {
            assertNull(HeadTexture.parse(raw), raw);
        }
    }
}
