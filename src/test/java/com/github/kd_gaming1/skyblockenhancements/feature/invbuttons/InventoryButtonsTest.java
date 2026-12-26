package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons.ClickDebouncer;
import java.net.URI;
import org.junit.jupiter.api.Test;

class InventoryButtonsTest {

    @Test
    void resolvePlaceholdersReplacesPlayerName() {
        assertEquals(
                "https://sky.shiiyu.moe/stats/Steve",
                ButtonActions.resolvePlaceholders("https://sky.shiiyu.moe/stats/{player}", "Steve"));
        assertEquals(
                "Hi Steve, from Steve!",
                ButtonActions.resolvePlaceholders("Hi {player}, from {player}!", "Steve"));
        assertEquals("plain text", ButtonActions.resolvePlaceholders("plain text", "Steve"));
        assertEquals("", ButtonActions.resolvePlaceholders(null, "Steve"));
        assertEquals("stats/", ButtonActions.resolvePlaceholders("stats/{player}", null));
    }

    @Test
    void clickDebouncerBlocksWithinWindowAndResetsCleanly() {
        long window = 200_000_000L;
        ClickDebouncer debouncer = new ClickDebouncer(window);

        assertTrue(debouncer.tryAcquire(1_000_000_000L));
        assertFalse(debouncer.tryAcquire(1_100_000_000L));
        assertFalse(debouncer.tryAcquire(1_199_999_999L));
        assertTrue(debouncer.tryAcquire(1_200_000_000L));
        assertFalse(debouncer.tryAcquire(1_300_000_000L));

        debouncer.reset();
        assertTrue(debouncer.tryAcquire(1_300_000_000L));
    }

    @Test
    void parseSafeHttpUriAllowsHttpAndHttpsOnly() {
        URI https = ButtonActions.parseSafeHttpUri("https://wiki.hypixel.net/Main_Page");
        assertNotNull(https);
        assertEquals("wiki.hypixel.net", https.getHost());

        URI http = ButtonActions.parseSafeHttpUri("http://example.com/path?a=1");
        assertNotNull(http);

        assertNull(ButtonActions.parseSafeHttpUri("file:///etc/passwd"));
        assertNull(ButtonActions.parseSafeHttpUri("javascript:alert(1)"));
        assertNull(ButtonActions.parseSafeHttpUri("not a url"));
        assertNull(ButtonActions.parseSafeHttpUri(""));
        assertNull(ButtonActions.parseSafeHttpUri(null));
    }

    @Test
    void linksWithoutASchemeUseHttps() {
        assertEquals("https://wiki.hypixel.net/Main_Page",
                ButtonActions.parseSafeHttpUri("wiki.hypixel.net/Main_Page").toString());
        assertEquals("https://example.com:8080/map",
                ButtonActions.parseSafeHttpUri("example.com:8080/map").toString());
        assertEquals("https://localhost:8100", ButtonActions.parseSafeHttpUri("localhost:8100").toString());
        assertEquals("https://127.0.0.1:8100?a=1", ButtonActions.parseSafeHttpUri("127.0.0.1:8100?a=1").toString());
        assertEquals("http://localhost:8100", ButtonActions.parseSafeHttpUri("http://localhost:8100").toString());
        assertTrue(ButtonActions.isUsableLink("sky.shiiyu.moe/stats/{player}"));
        assertFalse(ButtonActions.isUsableLink("mailto:someone@example.com"));
        assertFalse(ButtonActions.isUsableLink("/Main_Page"));
    }

    @Test
    void chatMessagesAreOneCleanLineOfAtMost256Characters() {
        assertEquals("/warp hub", ButtonActions.toChatMessage("  /warp hub \n/warp home"));
        assertEquals("aclick", ButtonActions.toChatMessage("\u00A7aclick"));
        assertEquals(256, ButtonActions.toChatMessage("x".repeat(300)).length());
    }
}
