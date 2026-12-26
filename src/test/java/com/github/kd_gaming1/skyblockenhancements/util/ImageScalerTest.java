package com.github.kd_gaming1.skyblockenhancements.util;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ImageScalerTest {

    @Test
    void averagesThePixelsItReplaces() {
        int[] pixels = {0xFF000000, 0xFFFFFFFF, 0xFFFF0000, 0xFFFF0000};
        assertArrayEquals(new int[] {0xFF808080, 0xFFFF0000}, ImageScaler.shrink(pixels, 4, 1, 2, 1));
    }

    @Test
    void transparentPixelsDoNotDarkenTheEdge() {
        assertArrayEquals(new int[] {0x80FF0000}, ImageScaler.shrink(new int[] {0xFFFF0000, 0x00000000}, 2, 1, 1, 1));
        assertArrayEquals(new int[] {0}, ImageScaler.shrink(new int[] {0x00FFFFFF, 0x00FFFFFF}, 2, 1, 1, 1));
    }

    @Test
    void keepsOneColorAtUnevenSizes() {
        int[] pixels = new int[500 * 333];
        Arrays.fill(pixels, 0xFF336699);
        int[] result = ImageScaler.shrink(pixels, 500, 333, 64, 43);
        assertEquals(64 * 43, result.length);
        for (int pixel : result) {
            assertEquals(0xFF336699, pixel);
        }
    }
}
