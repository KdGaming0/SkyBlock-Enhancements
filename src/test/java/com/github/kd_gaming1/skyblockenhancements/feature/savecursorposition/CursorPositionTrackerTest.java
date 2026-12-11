package com.github.kd_gaming1.skyblockenhancements.feature.savecursorposition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.savecursorposition.CursorPositionTracker.CursorPosition;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class CursorPositionTrackerTest {

    @Test
    void restoresWithinToleranceAndConsumesOnce() {
        AtomicLong clock = new AtomicLong(1000L);
        CursorPositionTracker tracker = new CursorPositionTracker(clock::get);

        tracker.save(320.5, 180.25, 960.0, 540.0);

        clock.set(1500L);
        assertEquals(new CursorPosition(320.5, 180.25), tracker.consumeIfValid(960.0, 540.0, 500L, false));
        // Second call must return null (one-shot)
        assertNull(tracker.consumeIfValid(960.0, 540.0, 500L, false));
    }

    @Test
    void expiresAfterToleranceWindow() {
        AtomicLong clock = new AtomicLong(1000L);
        CursorPositionTracker tracker = new CursorPositionTracker(clock::get);

        tracker.save(100.0, 200.0, 960.0, 540.0);

        clock.set(1501L);
        assertNull(tracker.consumeIfValid(960.0, 540.0, 500L, false));
    }

    @Test
    void neverResetIgnoresToleranceWindow() {
        AtomicLong clock = new AtomicLong(1000L);
        CursorPositionTracker tracker = new CursorPositionTracker(clock::get);

        tracker.save(250.0, 350.0, 960.0, 540.0);

        clock.set(10_000_000L);
        assertEquals(new CursorPosition(250.0, 350.0), tracker.consumeIfValid(960.0, 540.0, 500L, true));
    }

    @Test
    void neverResetStillRejectsWindowResize() {
        AtomicLong clock = new AtomicLong(1000L);
        CursorPositionTracker tracker = new CursorPositionTracker(clock::get);

        tracker.save(250.0, 350.0, 960.0, 540.0);

        clock.set(10_000_000L);
        assertNull(tracker.consumeIfValid(640.0, 360.0, 500L, true));
    }

    @Test
    void rejectsWhenWindowCenterChanged() {
        AtomicLong clock = new AtomicLong(1000L);
        CursorPositionTracker tracker = new CursorPositionTracker(clock::get);

        tracker.save(100.0, 200.0, 960.0, 540.0);

        clock.set(1050L);
        assertNull(tracker.consumeIfValid(640.0, 360.0, 500L, false));
    }

    @Test
    void allowsSubPixelCenterDifference() {
        AtomicLong clock = new AtomicLong(1000L);
        CursorPositionTracker tracker = new CursorPositionTracker(clock::get);

        tracker.save(123.0, 456.0, 960.0, 540.0);

        clock.set(1050L);
        assertEquals(new CursorPosition(123.0, 456.0), tracker.consumeIfValid(960.5, 539.5, 500L, false));
    }

    @Test
    void clearDiscardsSavedPosition() {
        CursorPositionTracker tracker = new CursorPositionTracker(() -> 1000L);
        tracker.save(10.0, 20.0, 960.0, 540.0);
        tracker.clear();
        assertNull(tracker.consumeIfValid(960.0, 540.0, 500L, false));
    }

    @Test
    void filterAllAlwaysPasses() {
        assertTrue(CursorPositionTracker.passesTitleFilter("SkyBlock Menu", CursorFilterMode.ALL, List.of()));
        assertTrue(CursorPositionTracker.passesTitleFilter(null, CursorFilterMode.ALL, List.of("Auction")));
    }

    @Test
    void filterWhitelistMatchesCaseInsensitiveSubstrings() {
        List<String> list = Arrays.asList(null, "  ", "Bazaar", "  skyblock menu ");
        assertTrue(CursorPositionTracker.passesTitleFilter("Bazaar ➜ Farming", CursorFilterMode.WHITELIST, list));
        assertTrue(CursorPositionTracker.passesTitleFilter("SKYBLOCK MENU", CursorFilterMode.WHITELIST, list));
        assertFalse(CursorPositionTracker.passesTitleFilter("Auction House", CursorFilterMode.WHITELIST, list));
        assertFalse(CursorPositionTracker.passesTitleFilter("Bazaar", CursorFilterMode.WHITELIST, List.of()));
    }

    @Test
    void filterBlacklistSkipsMatchingTitles() {
        List<String> list = Arrays.asList(null, "", "Anvil", "  Craft ");
        assertFalse(CursorPositionTracker.passesTitleFilter("Reforge Anvil", CursorFilterMode.BLACKLIST, list));
        assertFalse(CursorPositionTracker.passesTitleFilter("CRAFT ITEM", CursorFilterMode.BLACKLIST, list));
        assertTrue(CursorPositionTracker.passesTitleFilter("SkyBlock Menu", CursorFilterMode.BLACKLIST, list));
        assertTrue(CursorPositionTracker.passesTitleFilter("SkyBlock Menu", CursorFilterMode.BLACKLIST, List.of()));
    }
}
