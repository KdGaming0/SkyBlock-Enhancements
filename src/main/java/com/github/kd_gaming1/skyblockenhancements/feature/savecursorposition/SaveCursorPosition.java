package com.github.kd_gaming1.skyblockenhancements.feature.savecursorposition;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.savecursorposition.CursorPositionTracker.CursorPosition;
import com.github.kd_gaming1.skyblockenhancements.util.GuiContext;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.jetbrains.annotations.Nullable;

/**
 * Preserves mouse cursor coordinates across container screen transitions (e.g., Hypixel SkyBlock
 * menus) instead of resetting the cursor to the center of the window.
 */
public final class SaveCursorPosition {

    private static final CursorPositionTracker TRACKER = new CursorPositionTracker();

    private SaveCursorPosition() {}

    /** Clears any saved cursor position. */
    public static void clear() {
        TRACKER.clear();
    }

    /** Called from {@code MouseHandler#grabMouse} before vanilla re-centers {@code xpos}/{@code ypos}. */
    public static void onGrabMouse(
            double cursorX, double cursorY, double middleX, double middleY) {
        if (!SkyblockEnhancementsConfig.modEnabled || !SkyblockEnhancementsConfig.saveCursorPosition) {
            TRACKER.clear();
            return;
        }
        TRACKER.save(cursorX, cursorY, middleX, middleY);
    }

    /**
     * Called from {@code MouseHandler#releaseMouse} after vanilla computes the window center and
     * before {@code InputConstants.releaseMouse} warps the cursor.
     *
     * @return the saved cursor position to restore, or {@code null} to keep vanilla centering
     */
    public static @Nullable CursorPosition onReleaseMouse(
            double middleX, double middleY, @Nullable Screen newScreen) {
        if (!SkyblockEnhancementsConfig.modEnabled || !SkyblockEnhancementsConfig.saveCursorPosition) {
            TRACKER.clear();
            return null;
        }

        CursorPosition restored = TRACKER.consumeIfValid(
                middleX,
                middleY,
                SkyblockEnhancementsConfig.saveCursorPositionToleranceMs,
                SkyblockEnhancementsConfig.saveCursorPositionNeverReset);
        if (restored == null || !(newScreen instanceof AbstractContainerScreen<?>)) {
            return null;
        }

        String title = GuiContext.getTitleOrNull(newScreen);
        boolean allowed = CursorPositionTracker.passesTitleFilter(
                title != null ? title : "",
                SkyblockEnhancementsConfig.saveCursorPositionFilterMode,
                SkyblockEnhancementsConfig.saveCursorPositionFilterList);
        return allowed ? restored : null;
    }
}
