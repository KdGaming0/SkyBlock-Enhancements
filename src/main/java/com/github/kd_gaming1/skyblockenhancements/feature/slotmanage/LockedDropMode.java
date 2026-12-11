package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

/** Controls when a locked item may be dropped with the in-world drop key ({@code Q}). */
public enum LockedDropMode {
    /** Locked items can always be dropped with Q. */
    ALWAYS,
    /** Locked items can be dropped with Q only while inside a SkyBlock dungeon. */
    IN_DUNGEONS,
    /** Locked items can never be dropped with Q. */
    NEVER
}
