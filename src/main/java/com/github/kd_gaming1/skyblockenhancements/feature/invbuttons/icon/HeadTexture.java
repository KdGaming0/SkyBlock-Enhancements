package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the texture of a custom head from what websites offer: the Base64 text that describes it, its link or
 * only the hash at the end of that, or a {@code /give} command with one of these in it.
 */
public final class HeadTexture {

    public static final int MAX_LENGTH = 8192;

    /** The game does not load textures from anywhere else. */
    private static final Pattern TEXTURE_URL =
            Pattern.compile("https?://textures\\.minecraft\\.net/texture/[0-9a-fA-F]+");
    /** Real ones have about 64 digits, but leave out zeros at the start. */
    private static final String HASH = "[0-9a-fA-F]{32,128}";
    private static final Pattern ONLY_HASH = Pattern.compile(HASH);
    private static final Pattern LINK =
            Pattern.compile("(?<![\\w.-])textures\\.minecraft\\.net/texture/(" + HASH + ")(?![0-9a-fA-F])");
    /** Long enough for a texture. */
    private static final Pattern BASE64 = Pattern.compile("[A-Za-z0-9+/]{80,}={0,2}");

    private HeadTexture() {}

    /** The Base64 text of a head, or null if there is none. */
    public static String parse(String raw) {
        String text = raw.replaceAll("\\s", "");
        if (text.isEmpty() || text.length() > MAX_LENGTH) {
            return null;
        }
        if (isTexture(text)) {
            return text;
        }
        if (ONLY_HASH.matcher(text).matches()) {
            return ofHash(text);
        }
        Matcher link = LINK.matcher(text);
        if (link.find()) {
            return ofHash(link.group(1));
        }
        return BASE64.matcher(raw).results().map(MatchResult::group).filter(HeadTexture::isTexture).findFirst().orElse(null);
    }

    static String ofHash(String hash) {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    private static boolean isTexture(String text) {
        try {
            String json = new String(Base64.getDecoder().decode(text), StandardCharsets.UTF_8);
            JsonElement url = child(child(child(JsonParser.parseString(json), "textures"), "SKIN"), "url");
            return url instanceof JsonPrimitive value && TEXTURE_URL.matcher(value.getAsString()).matches();
        } catch (RuntimeException e) {
            return false; // Not Base64, or not JSON.
        }
    }

    private static JsonElement child(JsonElement parent, String key) {
        return parent instanceof JsonObject object ? object.get(key) : null;
    }
}
