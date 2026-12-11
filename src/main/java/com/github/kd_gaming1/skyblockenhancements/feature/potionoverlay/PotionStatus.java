package com.github.kd_gaming1.skyblockenhancements.feature.potionoverlay;

import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;

/**
 * Toggle status of a slot in Hypixel SkyBlock's "Toggle Potion Effects" or "Personal Compactor" GUIs.
 */
public enum PotionStatus {
    NONE,
    ENABLED,
    DISABLED;

    private static final String DISABLED_MARKER = "DISABLED";
    private static final String ENABLED_MARKER = "ENABLED";

    /**
     * Classifies a single lore line (raw with {@code §} codes or already stripped).
     */
    public static PotionStatus classifyLine(String rawLine) {
        if (rawLine == null || rawLine.isEmpty()) {
            return NONE;
        }
        boolean hasD = rawLine.indexOf('D') >= 0;
        boolean hasE = rawLine.indexOf('E') >= 0;
        if (!hasD && !hasE) {
            return NONE;
        }
        String stripped = TextUtil.stripColorCodes(rawLine);
        if (hasD && stripped.contains(DISABLED_MARKER)) {
            return DISABLED;
        }
        if (hasE && stripped.contains(ENABLED_MARKER)) {
            return ENABLED;
        }
        return NONE;
    }
}
