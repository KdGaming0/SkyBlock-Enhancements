package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonActions.PlaceholderContext;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons.ClickDebouncer;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SwitchPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ToggleSetting;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonStore;
import java.net.URI;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class InventoryButtonsTest {

    @Test
    void resolvePlaceholdersReplacesPlayerName() {
        PlaceholderContext steve = new PlaceholderContext("Steve", null, null, null, null);
        assertEquals(
                "https://sky.shiiyu.moe/stats/Steve",
                ButtonActions.resolvePlaceholders("https://sky.shiiyu.moe/stats/{player}", steve));
        assertEquals(
                "Hi Steve, from Steve!",
                ButtonActions.resolvePlaceholders("Hi {player}, from {player}!", steve));
        assertEquals("plain text", ButtonActions.resolvePlaceholders("plain text", steve));
        assertEquals("", ButtonActions.resolvePlaceholders(null, steve));
        assertEquals("stats/", ButtonActions.resolvePlaceholders("stats/{player}", null));
    }

    @Test
    void resolvePlaceholdersSupportsCoordinatesAndIsland() {
        PlaceholderContext ctx = new PlaceholderContext("Steve", 512, 64, -128, "Crystal Hollows");
        assertEquals(
                "/pc x: 512, y: 64, z: -128 | Crystal Hollows",
                ButtonActions.resolvePlaceholders("/pc {coords} | {island}", ctx));
        assertEquals(
                "512 64 -128",
                ButtonActions.resolvePlaceholders("{x} {y} {z}", ctx));
        assertEquals(
                "{Steve}",
                ButtonActions.resolvePlaceholders("{{player}}", ctx));
        assertEquals(
                "keep {unknown} and {unclosed",
                ButtonActions.resolvePlaceholders("keep {unknown} and {unclosed", ctx));

        PlaceholderContext empty = new PlaceholderContext(null, null, null, null, null);
        assertEquals(
                "pos= island=",
                ButtonActions.resolvePlaceholders("pos={coords}{x}{y}{z} island={island}", empty));

        // Single-pass: a substituted value containing another token is not expanded again.
        PlaceholderContext nested = new PlaceholderContext("{island}", 1, 2, 3, "Hub");
        assertEquals("{island}", ButtonActions.resolvePlaceholders("{player}", nested));
    }

    @Test
    void resolveUrlPlaceholdersEncodesSpacesAndSpecialChars() {
        PlaceholderContext ctx = new PlaceholderContext("Steve", 10, 64, -5, "Crystal Hollows");
        assertEquals(
                "https://wiki.hypixel.net/Crystal%20Hollows",
                ButtonActions.resolveUrlPlaceholders("https://wiki.hypixel.net/{island}", ctx));
        assertTrue(ButtonActions.isUsableLink("wiki.hypixel.net/{island}"));
        assertTrue(ButtonActions.isUsableLink("example.com/map?x={x}&y={y}&z={z}"));
        assertTrue(ButtonActions.isUsableLink("example.com/map?pos={coords}"));
        assertFalse(ButtonActions.isUsableLink("example.com/{unknown}"));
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

    @Test
    void tooltipIsOnlyTheNameIfThatSaysEnough() {
        ShortcutButton hub = ButtonStore.createStarterPreset().buttons().getFirst();
        assertEquals(List.of("Hub"), shortTooltip(hub));
        assertEquals(List.of("Hub", "/warp hub"), lines(ButtonRenderer.buildTooltip(hub, _ -> null)));

        assertEquals(List.of("/warp hub"), shortTooltip(hub.withLabel("")));
        assertEquals(3, shortTooltip(hub.withAction(ClickTrigger.RIGHT, new RunCommand("/hub"))).size());
        assertEquals(2, shortTooltip(hub.withAction(ClickTrigger.LEFT, null)
                .withAction(ClickTrigger.RIGHT, new RunCommand("/hub"))).size());
        // Says that the preset is missing.
        assertEquals(2, shortTooltip(hub.withAction(ClickTrigger.LEFT, new SwitchPreset("gone"))).size());
        assertEquals(2, shortTooltip(hub.withAction(ClickTrigger.LEFT, new ToggleSetting("gone"))).size());
    }

    private static List<String> shortTooltip(ShortcutButton button) {
        return lines(ButtonRenderer.buildShortTooltip(button, _ -> null));
    }

    private static List<String> lines(List<Component> tooltip) {
        return tooltip.stream().map(Component::getString).toList();
    }
}
