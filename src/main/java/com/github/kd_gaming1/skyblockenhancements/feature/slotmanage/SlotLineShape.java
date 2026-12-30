package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;

/**
 * What the lines between bound slots look like, except for their color.
 *
 * @param width in pixels of the GUI, like {@code dashLength}. Has one decimal
 * @param dashLength kept while the line is not {@code dashed}
 */
public record SlotLineShape(SlotBindLineStyle style, float width, boolean dashed, int dashLength) {

    public static final float MIN_WIDTH = 0.5f;
    public static final float MAX_WIDTH = 2f;
    public static final int MIN_DASH = 2;
    public static final int MAX_DASH = 12;

    /** The config has null for a style it does not know, such as Elbow, which older versions had. */
    public SlotLineShape {
        style = style != null ? style : SlotBindLineStyle.STRAIGHT;
        width = Math.round(Math.clamp(width, MIN_WIDTH, MAX_WIDTH) * 10) / 10f;
        dashLength = Math.clamp(dashLength, MIN_DASH, MAX_DASH);
    }

    public static SlotLineShape fromConfig() {
        return new SlotLineShape(
                SkyblockEnhancementsConfig.slotBindLineStyle,
                SkyblockEnhancementsConfig.slotBindLineWidth,
                SkyblockEnhancementsConfig.slotBindDashedLines,
                SkyblockEnhancementsConfig.slotBindDashLength);
    }

    public SlotLineShape withStyle(SlotBindLineStyle value) {
        return new SlotLineShape(value, width, dashed, dashLength);
    }

    public SlotLineShape withWidth(float value) {
        return new SlotLineShape(style, value, dashed, dashLength);
    }

    public SlotLineShape withDashed(boolean value) {
        return new SlotLineShape(style, width, value, dashLength);
    }

    public SlotLineShape withDashLength(int value) {
        return new SlotLineShape(style, width, dashed, value);
    }
}
