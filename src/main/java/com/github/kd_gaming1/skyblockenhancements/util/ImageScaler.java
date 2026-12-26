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
            for (int x = 0; x < newWidth; x++) {
                result[y * newWidth + x] =
                        average(pixels, width, height, x * scaleX, y * scaleY, (x + 1) * scaleX, (y + 1) * scaleY);
            }
        }
        return result;
    }

    private static int average(
            int[] pixels, int width, int height, double left, double top, double right, double bottom) {
        double alpha = 0;
        double red = 0;
        double green = 0;
        double blue = 0;
        double area = 0;
        for (int y = (int) top; y < Math.min(height, Math.ceil(bottom)); y++) {
            double coveredY = Math.min(bottom, y + 1) - Math.max(top, y);
            for (int x = (int) left; x < Math.min(width, Math.ceil(right)); x++) {
                double covered = coveredY * (Math.min(right, x + 1) - Math.max(left, x));
                int pixel = pixels[y * width + x];
                double weight = covered * (pixel >>> 24);
                area += covered;
                alpha += weight;
                red += weight * (pixel >> 16 & 0xFF);
                green += weight * (pixel >> 8 & 0xFF);
                blue += weight * (pixel & 0xFF);
            }
        }
        if (alpha <= 0) {
            return 0;
        }
        return channel(alpha / area) << 24 | channel(red / alpha) << 16 | channel(green / alpha) << 8 | channel(blue / alpha);
    }

    private static int channel(double value) {
        return Math.clamp(Math.round(value), 0, 255);
    }
}
