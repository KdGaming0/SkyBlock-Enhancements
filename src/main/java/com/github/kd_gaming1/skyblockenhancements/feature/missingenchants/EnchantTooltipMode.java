package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

/** Controls when missing/not-maxed enchantment lines are shown in item tooltips. */
public enum EnchantTooltipMode {
    /** Shows a compact summary line by default and expands to the full list while holding Shift. */
    COMPACT_UNTIL_SHIFT,
    /** Completely hidden unless Shift is held, then shows the full list. */
    SHIFT_ONLY,
    /** Always shows the full expanded list without needing Shift. */
    ALWAYS
}
