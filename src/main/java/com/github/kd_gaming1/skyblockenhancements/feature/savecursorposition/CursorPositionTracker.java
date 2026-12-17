package com.github.kd_gaming1.skyblockenhancements.feature.savecursorposition;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.LongSupplier;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-Java state machine for saving and restoring the cursor position across container screen
 * transitions.
 */
public final class CursorPositionTracker {

    private static final double CENTER_EPSILON = 1.0;

    private final LongSupplier clock;
    private @Nullable SavedCursorPosition saved;

    public CursorPositionTracker() {
        this(() -> System.nanoTime() / 1_000_000L);
    }

    CursorPositionTracker(LongSupplier clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Saves the cursor position alongside the window center at the time of mouse grab. */
    public void save(double cursorX, double cursorY, double middleX, double middleY) {
        this.saved = new SavedCursorPosition(cursorX, cursorY, middleX, middleY, clock.getAsLong());
    }

    /** Discards any saved cursor state. */
    public void clear() {
        this.saved = null;
    }

    /**
     * Consumes the saved cursor position (one-shot) and returns it if the window center has not
     * changed and either {@code neverReset} is {@code true} or it is still within
     * {@code toleranceMs}.
     */
    public @Nullable CursorPosition consumeIfValid(
            double middleX, double middleY, long toleranceMs, boolean neverReset) {
        SavedCursorPosition last = this.saved;
        this.saved = null;
        if (last == null) {
            return null;
        }
        if (!neverReset) {
            long elapsed = clock.getAsLong() - last.savedAt();
            if (elapsed < 0 || elapsed > toleranceMs) {
                return null;
            }
        }
        if (Math.abs(last.middleX() - middleX) >= CENTER_EPSILON
                || Math.abs(last.middleY() - middleY) >= CENTER_EPSILON) {
            return null;
        }
        return new CursorPosition(last.cursorX(), last.cursorY());
    }

    /**
     * Evaluates whether a destination container title passes the configured whitelist/blacklist
     * filter (case-insensitive substring match).
     */
    public static boolean passesTitleFilter(
            @Nullable String containerTitle,
            @Nullable CursorFilterMode mode,
            @Nullable List<String> filterList) {
        if (mode == null || mode == CursorFilterMode.ALL) {
            return true;
        }
        if (filterList == null || filterList.isEmpty()) {
            return mode == CursorFilterMode.BLACKLIST;
        }

        String lowerTitle = containerTitle == null ? "" : containerTitle.toLowerCase(Locale.ROOT);
        for (String entry : filterList) {
            if (entry == null) {
                continue;
            }
            String trimmed = entry.trim().toLowerCase(Locale.ROOT);
            if (!trimmed.isEmpty() && lowerTitle.contains(trimmed)) {
                return mode == CursorFilterMode.WHITELIST;
            }
        }
        return mode == CursorFilterMode.BLACKLIST;
    }

    public record CursorPosition(double x, double y) {}

    private record SavedCursorPosition(
            double cursorX, double cursorY, double middleX, double middleY, long savedAt) {}
}
