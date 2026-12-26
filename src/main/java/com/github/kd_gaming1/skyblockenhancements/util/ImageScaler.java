package com.github.kd_gaming1.skyblockenhancements.util;

/** Makes images smaller by averaging, since the game skips pixels when it draws a large one small. */
public final class ImageScaler {

    private ImageScaler() {}

    /**
     * Pixels are ARGB, row by row. Transparent ones do not add their color to the result, which would
     * leave a dark edge.
     */
    public static int[] shrink(int[] pixels, int width, int height, int newWidth, int newHeight) {
        int[] result = new int[newWidth * newHeight];
        double scaleX = (double) width / newWidth;
        double scaleY = (double) height / newHeight;
        for (int y = 0; y < newHeight; y++) {
            double top = y * scaleY;
            double bottom = (y + 1) * scaleY;
            int yStart = (int) top;
            int yEnd = Math.min(height, (int) Math.ceil(bottom));
            int outRow = y * newWidth;
            for (int x = 0; x < newWidth; x++) {
                result[outRow + x] =
                        average(pixels, width, x * scaleX, (x + 1) * scaleX, top, bottom, yStart, yEnd);
            }
        }
        return result;
    }

    private static int average(
            int[] pixels,
            int width,
            double left,
            double right,
            double top,
            double bottom,
            int yStart,
            int yEnd) {
        int xStart = (int) left;
        int xEnd = Math.min(width, (int) Math.ceil(right));
        double alpha = 0;
        double red = 0;
        double green = 0;
        double blue = 0;
        double area = 0;
        for (int y = yStart; y < yEnd; y++) {
            double coveredY = Math.min(bottom, y + 1) - Math.max(top, y);
            int rowOffset = y * width;
            for (int x = xStart; x < xEnd; x++) {
                double covered = coveredY * (Math.min(right, x + 1) - Math.max(left, x));
                int pixel = pixels[rowOffset + x];
                int a = pixel >>> 24;
                area += covered;
                if (a != 0) {
                    double weight = covered * a;
                    alpha += weight;
                    red += weight * ((pixel >> 16) & 0xFF);
                    green += weight * ((pixel >> 8) & 0xFF);
                    blue += weight * (pixel & 0xFF);
                }
            }
        }
        if (alpha <= 0) {
            return 0;
        }
        double invAlpha = 1.0 / alpha;
        return channel(alpha / area) << 24
                | channel(red * invAlpha) << 16
                | channel(green * invAlpha) << 8
                | channel(blue * invAlpha);
    }

    private static int channel(double value) {
        return Math.clamp(Math.round(value), 0, 255);
    }
}
