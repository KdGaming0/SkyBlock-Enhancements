package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

/** Checks the Base64 text that describes the texture of a custom head. */
final class HeadTexture {

    static final int MAX_LENGTH = 8192;

    /** The game does not load textures from anywhere else. */
    private static final Pattern TEXTURE_URL =
            Pattern.compile("https?://textures\\.minecraft\\.net/texture/[0-9a-fA-F]+");

    private HeadTexture() {}

    /** The text without spaces and line breaks, or null if it is not a head texture. */
    static String parse(String raw) {
        String text = raw.replaceAll("\\s", "");
        if (text.isEmpty() || text.length() > MAX_LENGTH) {
            return null;
        }
        try {
            String json = new String(Base64.getDecoder().decode(text), StandardCharsets.UTF_8);
            JsonElement url = child(child(child(JsonParser.parseString(json), "textures"), "SKIN"), "url");
            return url instanceof JsonPrimitive value && TEXTURE_URL.matcher(value.getAsString()).matches()
                    ? text
                    : null;
        } catch (RuntimeException e) {
            return null; // Not Base64, or not JSON.
        }
    }

    private static JsonElement child(JsonElement parent, String key) {
        return parent instanceof JsonObject object ? object.get(key) : null;
    }
}
