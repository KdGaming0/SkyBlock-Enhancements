package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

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
    void rejectsEverythingElse() {
        for (String raw : new String[] {
            "", "   ", "hello", "not base64!", encode("text"), encode("[]"), encode("{}"), encode("{\"textures\":[]}"),
            encode("{\"textures\":{\"SKIN\":{\"url\":5}}}"),
            texture("http://example.com/texture/3ac16b07"),
            texture("http://textures.minecraft.net.example.com/texture/3ac16b07"),
            texture("http://textures.minecraft.net/texture/../x"),
            "A".repeat(HeadTexture.MAX_LENGTH + 1)
        }) {
            assertNull(HeadTexture.parse(raw), raw);
        }
    }
}
