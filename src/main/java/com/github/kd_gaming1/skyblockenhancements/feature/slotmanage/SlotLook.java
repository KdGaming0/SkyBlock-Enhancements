package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * The settings for locks and binds, which are the same for all layouts. Colors are {@code 0xAARRGGBB}.
 *
 * @param hoveredLines whether there are only lines for the hovered slot
 * @param gradient whether lines fade from the color of one outline to the other, instead of using {@code lineColor}
 */
public record SlotLook(
        LockedDropMode dropMode,
        LockCornerPosition corner,
        boolean tint,
        int tintColor,
        SlotBindVisibility outlines,
        SlotBindVisibility lines,
        boolean hoveredLines,
        SlotLineShape lineShape,
        boolean gradient,
        boolean matchRarity,
        int sourceColor,
        int targetColor,
        int lineColor,
        boolean sounds) {

    /** The config has null for a value it does not know. */
    public static SlotLook fromConfig() {
        return new SlotLook(
                Objects.requireNonNullElse(SkyblockEnhancementsConfig.dropLockedItemsWithQ, LockedDropMode.NEVER),
                Objects.requireNonNullElse(SkyblockEnhancementsConfig.lockCornerPosition, LockCornerPosition.TOP_LEFT),
                SkyblockEnhancementsConfig.showLockedSlotTint,
                SlotOverlayRenderer.lockTintArgb(),
                Objects.requireNonNullElse(
                        SkyblockEnhancementsConfig.slotBindOutlineVisibility, SlotBindVisibility.HIDDEN),
                Objects.requireNonNullElse(
                        SkyblockEnhancementsConfig.slotBindLineVisibility, SlotBindVisibility.HIDDEN),
                SkyblockEnhancementsConfig.slotBindHoveredLines,
                SlotLineShape.fromConfig(),
                SkyblockEnhancementsConfig.slotBindGradientLines,
                SkyblockEnhancementsConfig.slotBindMatchItemRarity,
                SlotOverlayRenderer.sourceArgb(),
                SlotOverlayRenderer.targetArgb(),
                SlotOverlayRenderer.lineArgb(),
                SkyblockEnhancementsConfig.slotManageSounds);
    }

    public SlotLook withDropMode(LockedDropMode value) {
        return new SlotLook(value, corner, tint, tintColor, outlines, lines, hoveredLines, lineShape, gradient,
                matchRarity, sourceColor, targetColor, lineColor, sounds);
    }

    public SlotLook withCorner(LockCornerPosition value) {
        return new SlotLook(dropMode, value, tint, tintColor, outlines, lines, hoveredLines, lineShape, gradient,
                matchRarity, sourceColor, targetColor, lineColor, sounds);
    }

    public SlotLook withTint(boolean value) {
        return new SlotLook(dropMode, corner, value, tintColor, outlines, lines, hoveredLines, lineShape, gradient,
                matchRarity, sourceColor, targetColor, lineColor, sounds);
    }

    public SlotLook withTintColor(int value) {
        return new SlotLook(dropMode, corner, tint, value, outlines, lines, hoveredLines, lineShape, gradient,
                matchRarity, sourceColor, targetColor, lineColor, sounds);
    }

    public SlotLook withOutlines(SlotBindVisibility value) {
        return new SlotLook(dropMode, corner, tint, tintColor, value, lines, hoveredLines, lineShape, gradient,
                matchRarity, sourceColor, targetColor, lineColor, sounds);
    }

    public SlotLook withLines(SlotBindVisibility value) {
        return new SlotLook(dropMode, corner, tint, tintColor, outlines, value, hoveredLines, lineShape, gradient,
                matchRarity, sourceColor, targetColor, lineColor, sounds);
    }

    public SlotLook withHoveredLines(boolean value) {
        return new SlotLook(dropMode, corner, tint, tintColor, outlines, lines, value, lineShape, gradient,
                matchRarity, sourceColor, targetColor, lineColor, sounds);
    }

    public SlotLook withLineShape(UnaryOperator<SlotLineShape> change) {
        return new SlotLook(dropMode, corner, tint, tintColor, outlines, lines, hoveredLines, change.apply(lineShape), gradient,
                matchRarity, sourceColor, targetColor, lineColor, sounds);
    }

    public SlotLook withGradient(boolean value) {
        return new SlotLook(dropMode, corner, tint, tintColor, outlines, lines, hoveredLines, lineShape, value,
                matchRarity, sourceColor, targetColor, lineColor, sounds);
    }

    public SlotLook withMatchRarity(boolean value) {
        return new SlotLook(dropMode, corner, tint, tintColor, outlines, lines, hoveredLines, lineShape, gradient,
                value, sourceColor, targetColor, lineColor, sounds);
    }

    public SlotLook withSourceColor(int value) {
        return new SlotLook(dropMode, corner, tint, tintColor, outlines, lines, hoveredLines, lineShape, gradient,
                matchRarity, value, targetColor, lineColor, sounds);
    }

    public SlotLook withTargetColor(int value) {
        return new SlotLook(dropMode, corner, tint, tintColor, outlines, lines, hoveredLines, lineShape, gradient,
                matchRarity, sourceColor, value, lineColor, sounds);
    }

    public SlotLook withLineColor(int value) {
        return new SlotLook(dropMode, corner, tint, tintColor, outlines, lines, hoveredLines, lineShape, gradient,
                matchRarity, sourceColor, targetColor, value, sounds);
    }

    public SlotLook withSounds(boolean value) {
        return new SlotLook(dropMode, corner, tint, tintColor, outlines, lines, hoveredLines, lineShape, gradient,
                matchRarity, sourceColor, targetColor, lineColor, value);
    }
}
