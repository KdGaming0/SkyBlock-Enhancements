package com.github.kd_gaming1.skyblockenhancements.util;

/**
 * Shared hex color parsing utilities for config-driven overlays.
 */
public final class ColorUtil {

    private ColorUtil() {}

    /**
     * Parses a 6-digit hex color string (with or without leading {@code #}) into an {@code 0xRRGGBB}
     * integer. If an 8-digit {@code AARRGGBB} string is supplied, its RGB component is returned.
     * Returns {@code fallbackRgb & 0x00FFFFFF} on null or malformed input.
     */
    public static int parseRgb(String hex, int fallbackRgb) {
        if (hex == null) {
            return fallbackRgb & 0x00FFFFFF;
        }
        String s = hex.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        if (s.length() == 6) {
            try {
                return Integer.parseInt(s, 16) & 0x00FFFFFF;
            } catch (NumberFormatException ignored) {
                return fallbackRgb & 0x00FFFFFF;
            }
        }
        if (s.length() == 8) {
            try {
                return (int) (Long.parseLong(s, 16) & 0x00FFFFFFL);
            } catch (NumberFormatException ignored) {
                return fallbackRgb & 0x00FFFFFF;
            }
        }
        return fallbackRgb & 0x00FFFFFF;
    }

    /**
     * Parses a hex color string into an ARGB integer. If {@code hex} is 8 digits ({@code AARRGGBB}),
     * its embedded alpha is preserved; if 6 digits ({@code RRGGBB}), {@code defaultAlpha} (0–255)
     * is applied. Falls back to {@code (defaultAlpha << 24) | (fallbackRgb & 0x00FFFFFF)}.
     */
    public static int parseArgb(String hex, int defaultAlpha, int fallbackRgb) {
        int clampedAlpha = Math.clamp(defaultAlpha, 0, 255);
        if (hex != null) {
            String s = hex.trim();
            if (s.startsWith("#")) {
                s = s.substring(1);
            }
            if (s.length() == 8) {
                try {
                    return (int) Long.parseLong(s, 16);
                } catch (NumberFormatException ignored) {
                    // fall through to fallback
                }
            }
        }
        int rgb = parseRgb(hex, fallbackRgb);
        return (clampedAlpha << 24) | rgb;
    }
}
