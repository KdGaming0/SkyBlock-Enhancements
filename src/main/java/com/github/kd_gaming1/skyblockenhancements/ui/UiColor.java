package com.github.kd_gaming1.skyblockenhancements.ui;

import java.util.Locale;

/** Color math and hex codes for {@link UiColorPicker}. Does not use Minecraft code. */
public final class UiColor {

    private UiColor() {}

    /** Hue, saturation and brightness, each from 0 to 1. */
    public record Hsv(float hue, float saturation, float brightness) {

        /** Returns {@code 0xRRGGBB}. */
        public int toRgb() {
            float sector = hue * 6 % 6;
            float chroma = brightness * saturation;
            float second = chroma * (1 - Math.abs(sector % 2 - 1));
            float low = brightness - chroma;
            return switch ((int) sector) {
                case 0 -> pack(chroma, second, 0, low);
                case 1 -> pack(second, chroma, 0, low);
                case 2 -> pack(0, chroma, second, low);
                case 3 -> pack(0, second, chroma, low);
                case 4 -> pack(second, 0, chroma, low);
                default -> pack(chroma, 0, second, low);
            };
        }

        /**
         * Takes over the color of {@code rgb}. Greys have no hue and black has no saturation either, so
         * those are kept, and a color can be dragged through them without losing its hue.
         */
        public Hsv withRgb(int rgb) {
            float red = ((rgb >> 16) & 0xFF) / 255f;
            float green = ((rgb >> 8) & 0xFF) / 255f;
            float blue = (rgb & 0xFF) / 255f;
            float max = Math.max(red, Math.max(green, blue));
            float range = max - Math.min(red, Math.min(green, blue));
            if (max == 0) {
                return new Hsv(hue, saturation, 0);
            }
            if (range == 0) {
                return new Hsv(hue, 0, max);
            }
            float sector;
            if (max == red) {
                sector = (green - blue) / range + (green < blue ? 6 : 0);
            } else if (max == green) {
                sector = (blue - red) / range + 2;
            } else {
                sector = (red - green) / range + 4;
            }
            return new Hsv(sector / 6, range / max, max);
        }

        private static int pack(float red, float green, float blue, float low) {
            return Math.round((red + low) * 255) << 16
                    | Math.round((green + low) * 255) << 8
                    | Math.round((blue + low) * 255);
        }
    }

    /** {@code #RRGGBB}, or {@code #AARRGGBB} with opacity. */
    public static String toHex(int color, boolean withOpacity) {
        return withOpacity
                ? String.format(Locale.ROOT, "#%08X", color)
                : String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    /**
     * Reads 6 hex digits, or also 8 with opacity, with or without {@code #}. Returns an opaque color
     * for 6 digits, and null for anything else.
     */
    public static Integer parseHex(String text, boolean withOpacity) {
        String digits = text.trim();
        if (digits.startsWith("#")) {
            digits = digits.substring(1);
        }
        if (!digits.matches(withOpacity ? "[0-9a-fA-F]{6}|[0-9a-fA-F]{8}" : "[0-9a-fA-F]{6}")) {
            return null;
        }
        int color = Integer.parseUnsignedInt(digits, 16);
        return digits.length() == 6 ? 0xFF000000 | color : color;
    }
}
