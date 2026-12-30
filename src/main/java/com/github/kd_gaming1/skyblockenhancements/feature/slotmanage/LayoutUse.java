package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

/** Where a {@link SlotLayout} is used by itself, see {@link SlotSetup#useOf}. */
public enum LayoutUse {
    /** Wherever no other layout is for the island. Always exactly one layout, which each SkyBlock profile has its own of. */
    EVERYWHERE,
    ISLANDS,
    /** Only after switching to it. */
    OFF
}
