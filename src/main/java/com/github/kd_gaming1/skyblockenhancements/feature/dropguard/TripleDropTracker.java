package com.github.kd_gaming1.skyblockenhancements.feature.dropguard;

import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Tracks consecutive rapid drop attempts on a single item key within a fixed time window.
 *
 * <p>Pure-Java state machine (no Minecraft runtime dependency) so timing and key-switching
 * behavior can be unit-tested deterministically.
 */
final class TripleDropTracker {

    static final long DEFAULT_WINDOW_MS = 1000L;
    static final int DEFAULT_REQUIRED_PRESSES = 3;

    private final long windowMs;
    private final int requiredPresses;
    private final LongSupplier clockMs;

    private String activeKey;
    private int pressCount;
    private long lastPressMs;

    TripleDropTracker() {
        this(DEFAULT_WINDOW_MS, DEFAULT_REQUIRED_PRESSES, () -> System.nanoTime() / 1_000_000L);
    }

    TripleDropTracker(long windowMs, int requiredPresses, LongSupplier clockMs) {
        if (windowMs <= 0) {
            throw new IllegalArgumentException("windowMs must be positive");
        }
        if (requiredPresses < 1) {
            throw new IllegalArgumentException("requiredPresses must be >= 1");
        }
        this.windowMs = windowMs;
        this.requiredPresses = requiredPresses;
        this.clockMs = Objects.requireNonNull(clockMs, "clockMs");
    }

    /**
     * Records a drop attempt for {@code key} and returns how many additional presses are still
     * required before the drop is allowed ({@code 0} means allowed, and the tracker resets).
     */
    int recordAttempt(String key) {
        Objects.requireNonNull(key, "key");
        long now = clockMs.getAsLong();
        long elapsed = now - lastPressMs;
        if (key.equals(activeKey) && elapsed >= 0L && elapsed <= windowMs) {
            pressCount++;
        } else {
            activeKey = key;
            pressCount = 1;
        }
        lastPressMs = now;

        int remaining = requiredPresses - pressCount;
        if (remaining <= 0) {
            reset();
            return 0;
        }
        return remaining;
    }

    void reset() {
        activeKey = null;
        pressCount = 0;
        lastPressMs = 0L;
    }
}
