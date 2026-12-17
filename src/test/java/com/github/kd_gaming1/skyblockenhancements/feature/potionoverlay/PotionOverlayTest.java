package com.github.kd_gaming1.skyblockenhancements.feature.potionoverlay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PotionOverlayTest {

    // ── Supported GUI titles ───────────────────────────────────────────────────

    @Test
    void matchesPotionAndPersonalCompactorTitles() {
        assertTrue(PotionOverlayRenderer.isSupportedTitle("Toggle Potion Effects"));
        assertTrue(PotionOverlayRenderer.isSupportedTitle("(1/2) Toggle Potion Effects"));
        assertTrue(PotionOverlayRenderer.isSupportedTitle("Personal Combat Compactor"));
        assertTrue(PotionOverlayRenderer.isSupportedTitle("Personal Fishing Compactor"));
        assertTrue(PotionOverlayRenderer.isSupportedTitle("Personal Mining Compactor"));
        assertTrue(PotionOverlayRenderer.isSupportedTitle("(1/2) Personal Farming Compactor"));
        assertTrue(PotionOverlayRenderer.isSupportedTitle("Personal Compactor 7000"));

        assertFalse(PotionOverlayRenderer.isSupportedTitle(null));
        assertFalse(PotionOverlayRenderer.isSupportedTitle(""));
        assertFalse(PotionOverlayRenderer.isSupportedTitle("Personal Deletor 7000"));
        assertFalse(PotionOverlayRenderer.isSupportedTitle("Super Compactor 3000"));
        assertFalse(PotionOverlayRenderer.isSupportedTitle("SkyBlock Menu"));
    }

    // ── PotionStatus ───────────────────────────────────────────────────────────

    @Test
    void classifiesPlainAndColorCodedLines() {
        assertEquals(PotionStatus.ENABLED, PotionStatus.classifyLine("Effect: ENABLED"));
        assertEquals(PotionStatus.DISABLED, PotionStatus.classifyLine("Effect: DISABLED"));
        assertEquals(PotionStatus.ENABLED, PotionStatus.classifyLine("§7Status: §a§lENABLED"));
        assertEquals(PotionStatus.DISABLED, PotionStatus.classifyLine("§7Status: §c§lDISABLED"));
        assertEquals(PotionStatus.ENABLED, PotionStatus.classifyLine("§aEN§aABLED"));
        assertEquals(PotionStatus.DISABLED, PotionStatus.classifyLine("§cDIS§cABLED"));
    }

    @Test
    void ignoresUnrelatedEmptyAndLowercaseLines() {
        assertEquals(PotionStatus.NONE, PotionStatus.classifyLine(null));
        assertEquals(PotionStatus.NONE, PotionStatus.classifyLine(""));
        assertEquals(PotionStatus.NONE, PotionStatus.classifyLine("§7Click to toggle this effect!"));
        assertEquals(PotionStatus.NONE, PotionStatus.classifyLine("enabled"));
        assertEquals(PotionStatus.NONE, PotionStatus.classifyLine("disabled"));
    }

    // ── PotionOverlayCache ─────────────────────────────────────────────────────

    @Test
    void cachesBitsetsAndRecomputesOnScreenStateOrItemChange() {
        PotionOverlayCache cache = new PotionOverlayCache();
        Object screenA = new Object();
        Object screenB = new Object();
        Object[] items = new Object[PotionOverlayCache.CAPACITY];
        for (int i = 0; i < items.length; i++) {
            items[i] = new Object();
        }
        AtomicInteger calls = new AtomicInteger();

        // First lookup populates cache for all 64 slots
        assertEquals(PotionStatus.ENABLED, cache.get(screenA, 1, 0, 90, items[0], i -> items[i], i -> {
            calls.incrementAndGet();
            return switch (i) {
                case 0, 10, 63 -> PotionStatus.ENABLED;
                case 5, 62 -> PotionStatus.DISABLED;
                default -> PotionStatus.NONE;
            };
        }));
        assertEquals(PotionOverlayCache.CAPACITY, calls.get());

        // Subsequent lookups with same screen, stateId, and item hit the cache (no extra classifier calls)
        assertEquals(PotionStatus.ENABLED, cache.get(screenA, 1, 10, 90, items[10], i -> items[i], i -> {
            calls.incrementAndGet();
            return PotionStatus.NONE;
        }));
        assertEquals(PotionStatus.ENABLED, cache.get(screenA, 1, 63, 90, items[63], i -> items[i], i -> PotionStatus.NONE));
        assertEquals(PotionStatus.DISABLED, cache.get(screenA, 1, 5, 90, items[5], i -> items[i], i -> PotionStatus.NONE));
        assertEquals(PotionStatus.DISABLED, cache.get(screenA, 1, 62, 90, items[62], i -> items[i], i -> PotionStatus.NONE));
        assertEquals(PotionStatus.NONE, cache.get(screenA, 1, 1, 90, items[1], i -> items[i], i -> PotionStatus.NONE));
        assertEquals(PotionStatus.NONE, cache.get(screenA, 1, -1, 90, items[0], i -> items[i], i -> PotionStatus.ENABLED));
        assertEquals(PotionStatus.NONE, cache.get(screenA, 1, 64, 90, items[0], i -> items[i], i -> PotionStatus.ENABLED));
        assertEquals(PotionOverlayCache.CAPACITY, calls.get());

        // In-place item replacement under a constant stateId reclassifies only that slot
        items[10] = new Object();
        assertEquals(PotionStatus.DISABLED, cache.get(screenA, 1, 10, 90, items[10], i -> items[i], i -> {
            calls.incrementAndGet();
            return PotionStatus.DISABLED;
        }));
        assertEquals(PotionOverlayCache.CAPACITY + 1, calls.get());
        assertEquals(PotionStatus.ENABLED, cache.getIfCached(screenA, 1, 0, items[0]));
        assertEquals(PotionStatus.DISABLED, cache.getIfCached(screenA, 1, 10, items[10]));

        // stateId change recomputes and replaces old bits
        assertEquals(PotionStatus.DISABLED, cache.get(screenA, 2, 10, 20, items[10], i -> items[i], i -> {
            calls.incrementAndGet();
            return i == 10 ? PotionStatus.DISABLED : PotionStatus.NONE;
        }));
        assertEquals(PotionStatus.NONE, cache.get(screenA, 2, 0, 20, items[0], i -> items[i], i -> PotionStatus.ENABLED));
        assertEquals(PotionOverlayCache.CAPACITY + 1 + 20, calls.get());

        // Screen instance change recomputes even with the same stateId
        assertEquals(PotionStatus.ENABLED, cache.get(screenB, 2, 0, 10, items[0], i -> items[i], i -> {
            calls.incrementAndGet();
            return i == 0 ? PotionStatus.ENABLED : PotionStatus.NONE;
        }));
        assertEquals(PotionOverlayCache.CAPACITY + 1 + 30, calls.get());
    }
}
