package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * What a {@link SlotLayout} does with the slots. They are numbered like in {@link SlotStore}.
 *
 * @param binds hotbar slots by the inventory slot that is bound to them
 * @param ownLocks a bit for each locked slot, or null if the layout uses those of the SkyBlock profile, as the
 *     default one always does
 * @param unusedLocks what {@code ownLocks} was before the layout went back to those of the profile, to have it again
 *     after changing back
 */
public record LayoutSlots(Map<Integer, Integer> binds, Long ownLocks, long unusedLocks) {

    public static final int HOTBAR_SLOTS = 9;
    /** Hotbar, inventory, armor and offhand. */
    public static final int SLOTS = 41;

    public static final LayoutSlots EMPTY = new LayoutSlots(Map.of(), null);

    public LayoutSlots {
        TreeMap<Integer, Integer> valid = new TreeMap<>();
        binds.forEach((source, hotbar) -> {
            if (canBind(source, hotbar)) {
                valid.put(source, hotbar);
            }
        });
        binds = Collections.unmodifiableMap(valid);
    }

    public LayoutSlots(Map<Integer, Integer> binds, Long ownLocks) {
        this(binds, ownLocks, 0);
    }

    public static boolean isHotbar(int slot) {
        return slot >= 0 && slot < HOTBAR_SLOTS;
    }

    /** Whether only one of the slots is in the hotbar, so that they can be bound in one order or the other. */
    public static boolean areOpposite(int slot, int other) {
        return isHotbar(slot) != isHotbar(other);
    }

    private static boolean canBind(int source, int hotbar) {
        return isHotbar(hotbar) && source >= HOTBAR_SLOTS && source < SLOTS;
    }

    public LayoutSlots withOwnLocks(Long locks) {
        return new LayoutSlots(binds, locks, unusedLocks);
    }

    /** Changes between own locks, which are the ones from last time, and those of the profile. */
    public LayoutSlots withOwnLocksUsed(boolean used) {
        if (used == (ownLocks != null)) {
            return this;
        }
        return used ? new LayoutSlots(binds, unusedLocks) : new LayoutSlots(binds, null, ownLocks);
    }

    /** Several inventory slots can be bound to one hotbar slot, but not the other way around. */
    public LayoutSlots withBind(int source, int hotbar) {
        Map<Integer, Integer> changed = new TreeMap<>(binds);
        if (canBind(source, hotbar)) {
            changed.put(source, hotbar);
        }
        return new LayoutSlots(changed, ownLocks, unusedLocks);
    }

    /** Removes the bind of an inventory slot, or all binds of a hotbar slot. */
    public LayoutSlots withoutBindsOf(int slot) {
        Map<Integer, Integer> changed = new TreeMap<>(binds);
        changed.entrySet().removeIf(bind -> bind.getKey() == slot || bind.getValue() == slot);
        return new LayoutSlots(changed, ownLocks, unusedLocks);
    }

    public LayoutSlots withoutBinds() {
        return new LayoutSlots(Map.of(), ownLocks, unusedLocks);
    }
}
