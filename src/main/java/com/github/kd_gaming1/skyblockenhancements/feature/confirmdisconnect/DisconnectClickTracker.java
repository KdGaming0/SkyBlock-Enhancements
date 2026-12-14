package com.github.kd_gaming1.skyblockenhancements.feature.confirmdisconnect;

/**
 * Tracks click count and expiration for multi-click disconnect confirmation.
 *
 * <p>Clicks must occur within {@link #CONFIRM_WINDOW_MS} of the previous click; otherwise the
 * sequence resets automatically.
 */
final class DisconnectClickTracker {

    private static final long CONFIRM_WINDOW_MS = 3_000L;

    private int clicks;
    private long lastClickMs;

    /**
     * Records a disconnect button click and returns how many more clicks are needed to confirm.
     *
     * @param requiredClicks total clicks required (e.g. 2 for double-click, 3 for triple-click)
     * @return {@code 0} when the disconnect is confirmed; otherwise the remaining click count
     */
    int recordClick(int requiredClicks) {
        if (requiredClicks <= 1) {
            reset();
            return 0;
        }

        long now = System.currentTimeMillis();
        if (clicks > 0 && now - lastClickMs > CONFIRM_WINDOW_MS) {
            clicks = 0;
        }

        clicks++;
        lastClickMs = now;

        int remaining = requiredClicks - clicks;
        if (remaining <= 0) {
            reset();
            return 0;
        }
        return remaining;
    }

    /**
     * Checks whether a pending confirmation sequence has timed out and resets it if so.
     *
     * @return {@code true} if an active pending sequence just expired
     */
    boolean checkExpired() {
        if (clicks > 0 && System.currentTimeMillis() - lastClickMs > CONFIRM_WINDOW_MS) {
            reset();
            return true;
        }
        return false;
    }

    void reset() {
        clicks = 0;
        lastClickMs = 0L;
    }
}
