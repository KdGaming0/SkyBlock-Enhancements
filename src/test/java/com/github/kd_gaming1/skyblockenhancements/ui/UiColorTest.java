package com.github.kd_gaming1.skyblockenhancements.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.github.kd_gaming1.skyblockenhancements.ui.UiColor.Hsv;
import org.junit.jupiter.api.Test;

class UiColorTest {

    private static final Hsv BLACK = new Hsv(0, 0, 0);

    @Test
    void convertsKnownColors() {
        assertEquals(0xFF0000, new Hsv(0, 1, 1).toRgb());
        assertEquals(0xFF0000, new Hsv(1, 1, 1).toRgb());
        assertEquals(0xFFFF00, new Hsv(1 / 6f, 1, 1).toRgb());
        assertEquals(0x00FF00, new Hsv(1 / 3f, 1, 1).toRgb());
        assertEquals(0x0000FF, new Hsv(2 / 3f, 1, 1).toRgb());
        assertEquals(0x808080, new Hsv(0.4f, 0, 128 / 255f).toRgb());
        assertEquals(0x000000, new Hsv(0.4f, 1, 0).toRgb());
    }

    @Test
    void everyColorSurvivesTheRoundTrip() {
        for (int red = 0; red <= 255; red += 5) {
            for (int green = 0; green <= 255; green += 5) {
                for (int blue = 0; blue <= 255; blue += 5) {
                    int rgb = red << 16 | green << 8 | blue;
                    assertEquals(rgb, BLACK.withRgb(rgb).toRgb());
                }
            }
        }
    }

    @Test
    void greysKeepTheHueAndBlackAlsoTheSaturation() {
        Hsv teal = new Hsv(0.5f, 0.7f, 0.6f);
        assertEquals(new Hsv(0.5f, 0, 1), teal.withRgb(0xFFFFFF));
        assertEquals(new Hsv(0.5f, 0.7f, 0), teal.withRgb(0x000000));
    }

    @Test
    void readsAndWritesHexCodes() {
        assertEquals("#00A0FF", UiColor.toHex(0xFF00A0FF, false));
        assertEquals("#0A00A0FF", UiColor.toHex(0x0A00A0FF, true));
        assertEquals(0xFF00A0FF, UiColor.parseHex(" #00a0ff ", false));
        assertEquals(0xFF00A0FF, UiColor.parseHex("00A0FF", true));
        assertEquals(0x0A00A0FF, UiColor.parseHex("#0A00A0FF", true));
        assertNull(UiColor.parseHex("#0A00A0FF", false));
        assertNull(UiColor.parseHex("#00A0F", true));
        assertNull(UiColor.parseHex("#00A0FG", false));
        assertNull(UiColor.parseHex("", false));
        assertNull(UiColor.parseHex("＃00A0FF", false));
        assertNull(UiColor.parseHex("#００A0FF", false));
        assertEquals(new Hsv(0.33f, 0.8f, 0.6f).toRgb(), UiColor.hsvToRgb(0.33f, 0.8f, 0.6f));
    }
}
