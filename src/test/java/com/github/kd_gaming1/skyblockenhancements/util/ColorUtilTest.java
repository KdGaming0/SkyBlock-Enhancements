package com.github.kd_gaming1.skyblockenhancements.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ColorUtilTest {

    @Test
    void parseRgbParsesSixAndEightDigitHex() {
        assertEquals(0x55FF55, ColorUtil.parseRgb("#55FF55", 0xFFFFFF));
        assertEquals(0x55FF55, ColorUtil.parseRgb("55ff55", 0xFFFFFF));
        assertEquals(0x112233, ColorUtil.parseRgb("#AA112233", 0xFFFFFF));
    }

    @Test
    void parseRgbFallsBackOnInvalidInput() {
        assertEquals(0xFFFF00, ColorUtil.parseRgb(null, 0xFFFF00));
        assertEquals(0xFFFF00, ColorUtil.parseRgb("#XYZ123", 0xFFFF00));
        assertEquals(0xFFFF00, ColorUtil.parseRgb("#123", 0xFFFF00));
    }

    @Test
    void parseArgbAppliesDefaultAlphaAndPreservesExplicitAlpha() {
        assertEquals(0xCC55FF55, ColorUtil.parseArgb("#55FF55", 0xCC, 0xFFFF00));
        assertEquals(0x80112233, ColorUtil.parseArgb("#80112233", 0xCC, 0xFFFF00));
        assertEquals(0xFF00FF00, ColorUtil.parseArgb("#00FF00", 300, 0x000000));
        assertEquals(0x0000FF00, ColorUtil.parseArgb("#00FF00", -5, 0x000000));
    }

    @Test
    void lightenMovesTowardWhite() {
        assertEquals(0x102030, ColorUtil.lighten(0x102030, 0));
        assertEquals(0xFFFFFF, ColorUtil.lighten(0x102030, 1));
        assertEquals(0x80FF80, ColorUtil.lighten(0x00FF00, 0.5f));
    }
}
