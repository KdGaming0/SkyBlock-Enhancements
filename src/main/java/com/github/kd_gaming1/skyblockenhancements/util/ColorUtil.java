package com.github.kd_gaming1.skyblockenhancements.util;

/**
 * Shared hex color parsing. The methods used by config-driven overlays do not allocate.
 */
public final class ColorUtil {

    private ColorUtil() {}

    /** Moves an {@code 0xRRGGBB} color toward white; {@code amount} is from 0 to 1. */
    public static int lighten(int rgb, float amount) {
        int result = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int channel = (rgb >> shift) & 0xFF;
            result |= Math.round(channel + (255 - channel) * amount) << shift;
        }
        return result;
    }

    /**
     * Parses a 6-digit hex color string (with or without leading {@code #}) into an {@code 0xRRGGBB}
     * integer. If an 8-digit {@code AARRGGBB} string is supplied, its RGB component is returned.
     * Returns {@code fallbackRgb & 0x00FFFFFF} on null or malformed input.
     */
    public static int parseRgb(String hex, int fallbackRgb) {
        int fallback = fallbackRgb & 0x00FFFFFF;
        if (hex == null) {
            return fallback;
        }
        int start = 0;
        int end = hex.length();
        while (start < end && hex.charAt(start) <= ' ') {
            start++;
        }
        while (end > start && hex.charAt(end - 1) <= ' ') {
            end--;
        }
        if (start < end && hex.charAt(start) == '#') {
            start++;
        }
        int len = end - start;
        if (len != 6 && len != 8) {
            return fallback;
        }
        int value = parseHexRange(hex, start, end);
        if (value == -1 && !isAllFs(hex, start, end)) {
            return fallback;
        }
        return value & 0x00FFFFFF;
    }

    /**
     * Parses a hex color string into an ARGB integer. If {@code hex} is 8 digits ({@code AARRGGBB}),
     * its embedded alpha is preserved; if 6 digits ({@code RRGGBB}), {@code defaultAlpha} (0–255)
     * is applied. Falls back to {@code (defaultAlpha << 24) | (fallbackRgb & 0x00FFFFFF)}.
     */
    public static int parseArgb(String hex, int defaultAlpha, int fallbackRgb) {
        int clampedAlpha = Math.clamp(defaultAlpha, 0, 255);
        int fallback = (clampedAlpha << 24) | (fallbackRgb & 0x00FFFFFF);
        if (hex == null) {
            return fallback;
        }
        int start = 0;
        int end = hex.length();
        while (start < end && hex.charAt(start) <= ' ') {
            start++;
        }
        while (end > start && hex.charAt(end - 1) <= ' ') {
            end--;
        }
        if (start < end && hex.charAt(start) == '#') {
            start++;
        }
        int len = end - start;
        if (len == 8) {
            int value = parseHexRange(hex, start, end);
            if (value == -1 && !isAllFs(hex, start, end)) {
                return fallback;
            }
            return value;
        }
        if (len == 6) {
            int value = parseHexRange(hex, start, end);
            if (value == -1 && !isAllFs(hex, start, end)) {
                return fallback;
            }
            return (clampedAlpha << 24) | (value & 0x00FFFFFF);
        }
        return fallback;
    }

    private static int parseHexRange(String hex, int start, int end) {
        int acc = 0;
        for (int i = start; i < end; i++) {
            int digit = hexDigit(hex.charAt(i));
            if (digit < 0) {
                return -1;
            }
            acc = (acc << 4) | digit;
        }
        return acc;
    }

    private static boolean isAllFs(String hex, int start, int end) {
        if (end - start != 8) {
            return false;
        }
        for (int i = start; i < end; i++) {
            char c = hex.charAt(i);
            if (c != 'F' && c != 'f') {
                return false;
            }
        }
        return true;
    }

    private static int hexDigit(char c) {
        if (c >= '0' && c <= '9') {
            return c - '0';
        }
        if (c >= 'a' && c <= 'f') {
            return c - 'a' + 10;
        }
        if (c >= 'A' && c <= 'F') {
            return c - 'A' + 10;
        }
        return -1;
    }
}
