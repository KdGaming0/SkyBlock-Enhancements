package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

/** Target level used to decide whether an applied enchantment is considered "not maxed". */
public enum NotMaxedLevelTarget {
    /** Compares against the full maximum level (including T6/T7/special books). */
    ABSOLUTE_MAX,
    /** Compares against the Enchantment Table maximum level when defined (ignores T6/T7 upgrades). */
    TABLE_MAX
}
