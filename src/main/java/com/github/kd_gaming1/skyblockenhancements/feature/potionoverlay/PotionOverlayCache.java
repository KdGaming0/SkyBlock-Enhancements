package com.github.kd_gaming1.skyblockenhancements.feature.potionoverlay;

import java.lang.ref.WeakReference;
import java.util.function.IntFunction;

/**
 * Per-screen, {@code stateId}-keyed 64-slot bitset cache for {@link PotionStatus} values.
 *
 * <p>Holding the screen key via {@link WeakReference} avoids retaining closed GUI screens.
 */
final class PotionOverlayCache {

    static final int CAPACITY = 64;

    private WeakReference<Object> cachedScreenRef = new WeakReference<>(null);
    private int cachedStateId = Integer.MIN_VALUE;
    private long enabledBitset = 0L;
    private long disabledBitset = 0L;

    /**
     * Returns the cached {@link PotionStatus} if {@code screen} and {@code stateId} match the
     * current cache, or {@code null} on a cache miss (allowing callers to skip lambda allocation
     * on the hot hit path).
     */
    PotionStatus getIfCached(Object screen, int stateId, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= CAPACITY) {
            return PotionStatus.NONE;
        }
        if (screen == null || cachedScreenRef.get() != screen || cachedStateId != stateId) {
            return null;
        }
        return statusForBit(slotIndex);
    }

    /**
     * Returns the cached {@link PotionStatus} for {@code slotIndex}, recomputing all slots
     * (up to {@value #CAPACITY}) whenever {@code screen} or {@code stateId} changes.
     */
    PotionStatus get(
            Object screen, int stateId, int slotIndex, int slotCount, IntFunction<PotionStatus> classifier) {
        if (slotIndex < 0 || slotIndex >= CAPACITY) {
            return PotionStatus.NONE;
        }
        if (screen == null || cachedScreenRef.get() != screen || cachedStateId != stateId) {
            recompute(screen, stateId, slotCount, classifier);
        }
        return statusForBit(slotIndex);
    }

    private PotionStatus statusForBit(int slotIndex) {
        long bit = 1L << slotIndex;
        if ((disabledBitset & bit) != 0L) {
            return PotionStatus.DISABLED;
        }
        if ((enabledBitset & bit) != 0L) {
            return PotionStatus.ENABLED;
        }
        return PotionStatus.NONE;
    }

    private void recompute(Object screen, int stateId, int slotCount, IntFunction<PotionStatus> classifier) {
        long enabled = 0L;
        long disabled = 0L;
        int limit = Math.min(Math.max(slotCount, 0), CAPACITY);

        for (int i = 0; i < limit; i++) {
            PotionStatus status = classifier.apply(i);
            if (status == PotionStatus.DISABLED) {
                disabled |= (1L << i);
            } else if (status == PotionStatus.ENABLED) {
                enabled |= (1L << i);
            }
        }

        cachedScreenRef = new WeakReference<>(screen);
        cachedStateId = stateId;
        enabledBitset = enabled;
        disabledBitset = disabled;
    }
}
