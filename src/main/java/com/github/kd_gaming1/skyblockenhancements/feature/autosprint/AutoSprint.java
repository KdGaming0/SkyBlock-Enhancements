package com.github.kd_gaming1.skyblockenhancements.feature.autosprint;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Supplies sprint key input while on SkyBlock with no GUI screen open, letting vanilla's
 * {@link LocalPlayer#aiStep()} enforce all normal sprint eligibility and stop conditions.
 */
public final class AutoSprint {

    private AutoSprint() {}

    /**
     * Returns whether sprint input should be treated as pressed for the given player tick.
     *
     * <p>Strictly equivalent to holding the sprint key: vanilla still handles movement direction,
     * hunger, blindness, sneaking, item use, collisions, and swimming restrictions.
     */
    public static boolean shouldSupplySprintInput(boolean original, LocalPlayer player) {
        if (original) {
            return true;
        }
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.autoSprint
                || !HypixelLocationState.isOnSkyblock()) {
            return false;
        }
        return shouldSupplySprint(
                false,
                true,
                true,
                SkyblockEnhancementsConfig.autoSprintInWater,
                player.isInWater(),
                Minecraft.getInstance().gui.screen() != null);
    }

    static boolean shouldSupplySprint(
            boolean original,
            boolean enabled,
            boolean onSkyblock,
            boolean allowInWater,
            boolean inWater,
            boolean screenOpen) {
        if (original) {
            return true;
        }
        return enabled && onSkyblock && !screenOpen && (allowInWater || !inWater);
    }
}
