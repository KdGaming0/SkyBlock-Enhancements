package com.github.kd_gaming1.skyblockenhancements.feature.potionoverlay;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.function.IntFunction;

/**
 * Per-screen, {@code stateId}- and item-identity-keyed 64-slot bitset cache for
 * {@link PotionStatus} values.
 *
 * <p>Holding the screen key via {@link WeakReference} avoids retaining closed GUI screens. Tracking
 * per-slot item references ensures in-place slot updates are detected even when the server leaves
 * {@code stateId} unchanged.
 */
final class PotionOverlayCache {

    static final int CAPACITY = 64;
    private static final WeakReference<Object> EMPTY_REF = new WeakReference<>(null);

    private WeakReference<Object> cachedScreenRef = EMPTY_REF;
    private int cachedStateId = Integer.MIN_VALUE;
    private long enabledBitset = 0L;
    private long disabledBitset = 0L;
    private final Object[] cachedItems = new Object[CAPACITY];

    /** Releases all strong item references and resets cached state. */
    void clear() {
        cachedScreenRef = EMPTY_REF;
        cachedStateId = Integer.MIN_VALUE;
        enabledBitset = 0L;
        disabledBitset = 0L;
        Arrays.fill(cachedItems, null);
    }

    /**
     * Returns the cached {@link PotionStatus} if {@code screen}, {@code stateId}, and the slot's
     * item reference all match the current cache, or {@code null} on a cache miss (allowing
     * callers to skip lambda allocation on the hot hit path).
     */
    PotionStatus getIfCached(Object screen, int stateId, int slotIndex, Object item) {
        if (slotIndex < 0 || slotIndex >= CAPACITY) {
            return PotionStatus.NONE;
        }
        if (screen == null
                || cachedScreenRef.get() != screen
                || cachedStateId != stateId
                || cachedItems[slotIndex] != item) {
            return null;
        }
        return statusForBit(slotIndex);
    }

    /**
     * Returns the cached {@link PotionStatus} for {@code slotIndex}, recomputing all slots
     * (up to {@value #CAPACITY}) when {@code screen} or {@code stateId} changes, or reclassifying
     * only {@code slotIndex} when its item reference changed under a constant {@code stateId}.
     */
    PotionStatus get(
            Object screen,
            int stateId,
            int slotIndex,
            int slotCount,
            Object item,
            IntFunction<Object> itemAt,
            IntFunction<PotionStatus> classifier) {
        if (slotIndex < 0 || slotIndex >= CAPACITY) {
            return PotionStatus.NONE;
        }
        if (screen == null || cachedScreenRef.get() != screen || cachedStateId != stateId) {
            recompute(screen, stateId, slotCount, itemAt, classifier);
        } else if (cachedItems[slotIndex] != item) {
            updateSlot(slotIndex, item, classifier.apply(slotIndex));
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

    private void updateSlot(int slotIndex, Object item, PotionStatus status) {
        long bit = 1L << slotIndex;
        enabledBitset &= ~bit;
        disabledBitset &= ~bit;
        if (status == PotionStatus.DISABLED) {
            disabledBitset |= bit;
        } else if (status == PotionStatus.ENABLED) {
            enabledBitset |= bit;
        }
        cachedItems[slotIndex] = item;
    }

    private void recompute(
            Object screen,
            int stateId,
            int slotCount,
            IntFunction<Object> itemAt,
            IntFunction<PotionStatus> classifier) {
        long enabled = 0L;
        long disabled = 0L;
        int limit = Math.min(Math.max(slotCount, 0), CAPACITY);

        for (int i = 0; i < limit; i++) {
            cachedItems[i] = itemAt.apply(i);
            PotionStatus status = classifier.apply(i);
            if (status == PotionStatus.DISABLED) {
                disabled |= (1L << i);
            } else if (status == PotionStatus.ENABLED) {
                enabled |= (1L << i);
            }
        }
        if (limit < CAPACITY) {
            Arrays.fill(cachedItems, limit, CAPACITY, null);
        }

        cachedScreenRef = new WeakReference<>(screen);
        cachedStateId = stateId;
        enabledBitset = enabled;
        disabledBitset = disabled;
    }
}
