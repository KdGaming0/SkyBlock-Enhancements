package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * A set of binds, and maybe locks, that the player can switch to. It is the same on every SkyBlock profile, except for
 * the default one, which always exists and has other {@code slots} on each profile.
 *
 * @param islands the SkyBlock islands it is switched to on. Never any for the default one
 * @param unusedIslands what {@code islands} was before the layout was no longer for islands, to have them again after
 *     changing back
 */
public record SlotLayout(
        String id, String name, LayoutSlots slots, List<String> islands, List<String> unusedIslands) {

    /** Everyone starts with this one. It has the binds from before there were layouts. */
    public static final String DEFAULT_ID = "default";
    public static final int MAX_NAME = 32;

    public SlotLayout {
        islands = List.copyOf(new LinkedHashSet<>(islands)); // Shared ones can have an island twice.
        unusedIslands = List.copyOf(unusedIslands);
    }

    public SlotLayout(String id, String name, LayoutSlots slots, List<String> islands) {
        this(id, name, slots, islands, List.of());
    }

    public SlotLayout(String id, String name, LayoutSlots slots) {
        this(id, name, slots, List.of());
    }

    public boolean isDefault() {
        return id.equals(DEFAULT_ID);
    }

    public SlotLayout withName(String newName) {
        return new SlotLayout(id, newName, slots, islands, unusedIslands);
    }

    public SlotLayout withSlots(LayoutSlots newSlots) {
        return new SlotLayout(id, name, newSlots, islands, unusedIslands);
    }

    public SlotLayout withIslands(List<String> newIslands) {
        return new SlotLayout(id, name, slots, newIslands, unusedIslands);
    }

    public SlotLayout withUnusedIslands(List<String> newIslands) {
        return new SlotLayout(id, name, slots, islands, newIslands);
    }
}
