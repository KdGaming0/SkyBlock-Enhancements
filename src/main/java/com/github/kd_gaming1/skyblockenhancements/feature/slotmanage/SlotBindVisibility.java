package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.google.gson.annotations.SerializedName;

/** When the outlines of bound slots are drawn, or the lines between them. The names are saved in the config. */
public enum SlotBindVisibility {
    /** Older versions had one more choice for lines, for the hovered slot. That is a setting of its own now. */
    @SerializedName(value = "ALWAYS", alternate = "HOVER_ONLY")
    ALWAYS,
    /** While holding the Slot Edit key or Shift. */
    ACTIVE_ONLY,
    /** While holding the Slot Edit key. */
    KEY_ONLY,
    /** While holding Shift. */
    SHIFT_ONLY,
    /** Never. What is shown while making a bind still is. */
    HIDDEN
}
