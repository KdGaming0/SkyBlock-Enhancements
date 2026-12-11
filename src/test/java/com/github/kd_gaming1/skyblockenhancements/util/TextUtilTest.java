package com.github.kd_gaming1.skyblockenhancements.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class TextUtilTest {

    @Test
    void stripColorCodesHandlesNullAndEmpty() {
        assertEquals("", TextUtil.stripColorCodes(null));
        assertEquals("", TextUtil.stripColorCodes(""));
    }

    @Test
    void stripColorCodesReturnsOriginalInstanceWhenNoFormattingPresent() {
        String plain = "Hyperion";
        assertSame(plain, TextUtil.stripColorCodes(plain));
    }

    @Test
    void stripColorCodesRemovesAllMinecraftCodes() {
        assertEquals("Profile ID: abc-123", TextUtil.stripColorCodes("§8Profile ID: §7abc-123"));
        assertEquals("Trailing §", TextUtil.stripColorCodes("Trailing §"));
    }
}
