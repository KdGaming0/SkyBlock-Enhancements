package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

/** Controls when connecting lines between bound slots are drawn. */
public enum SlotBindLineVisibility {
    /** Show lines while holding the Slot Edit key or Shift. */
    ACTIVE_ONLY,
    /** Only show lines for the currently hovered bound slot (always, no modifier needed). */
    HOVER_ONLY,
    /** Always show all connecting lines in the player inventory. */
    ALWAYS,
    /** Never draw connecting lines. */
    HIDDEN
}
