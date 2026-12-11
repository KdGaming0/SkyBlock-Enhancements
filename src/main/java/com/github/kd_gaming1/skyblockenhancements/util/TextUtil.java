package com.github.kd_gaming1.skyblockenhancements.util;

/**
 * Shared text and formatting helpers.
 */
public final class TextUtil {

    private TextUtil() {}

    /**
     * Strips Minecraft {@code §x} formatting codes without regex allocation. Returns the original
     * string unchanged when no {@code §} character is present.
     */
    public static String stripColorCodes(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        int first = raw.indexOf('§');
        if (first < 0) {
            return raw;
        }
        int len = raw.length();
        StringBuilder sb = new StringBuilder(len);
        sb.append(raw, 0, first);
        for (int i = first; i < len; i++) {
            char c = raw.charAt(i);
            if (c == '§' && i + 1 < len) {
                i++;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
