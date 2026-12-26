package com.github.kd_gaming1.skyblockenhancements.feature.fullbright;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.github.kd_gaming1.skyblockenhancements.util.KeybindCategories;
import com.mojang.blaze3d.platform.InputConstants;
import eu.midnightdust.lib.config.MidnightConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.function.Supplier;

/**
 * Adjustable fullbright (0–100% strength) with two paths:
 *
 * <ul>
 *   <li><b>Shader path (default):</b> feeds {@code FullbrightIntensity} into the lightmap UBO and
 *       blends toward white in {@code lightmap.fsh}, leaving vanilla's brightness slider untouched.
 *   <li><b>Gamma fallback path:</b> used automatically when Iris shaders are active or when {@code
 *       fullbrightUseGamma} is enabled, overriding {@code options.gamma} via {@code
 *       OptionInstance#get}.
 * </ul>
 */
public final class Fullbright {

    /**
     * Gamma value corresponding to 100% strength on the gamma fallback path ({@code
     * OptionInstanceMixin}).
     */
    public static final double GAMMA_SCALE = 15.0;

    private static KeyMapping toggleKey;
    private static int suppressGammaOverrideDepth;
    private static double cachedGammaStrength = Double.NaN;
    private static Double cachedGammaBoxed = GAMMA_SCALE;

    private Fullbright() {}

    public static void init() {
        toggleKey =
                KeyMappingHelper.registerKeyMapping(
                        new KeyMapping(
                                "key.skyblock_enhancements.fullbright",
                                InputConstants.UNKNOWN.getValue(),
                                KeybindCategories.GENERAL));
        ClientTickEvents.END_CLIENT_TICK.register(Fullbright::onEndTick);
    }

    private static void onEndTick(Minecraft client) {
        if (SkyblockEnhancementsConfig.modEnabled
                && SkyblockEnhancementsConfig.enableFullbright
                && !SkyblockEnhancementsConfig.fullbrightUseGamma) {
            IrisCompat.tick();
        }
        if (toggleKey == null) {
            return;
        }
        if (!SkyblockEnhancementsConfig.modEnabled) {
            while (toggleKey.consumeClick()) {
                // Drain queued keybind presses while the mod is disabled.
            }
            return;
        }
        boolean toggled = false;
        while (toggleKey.consumeClick()) {
            SkyblockEnhancementsConfig.enableFullbright =
                    !SkyblockEnhancementsConfig.enableFullbright;
            toggled = true;
        }
        if (toggled) {
            MidnightConfig.write(SkyblockEnhancements.MOD_ID);
            if (client.player != null) {
                HudFeedback.showOverlay(
                        SkyblockEnhancementsConfig.enableFullbright
                                ? "skyblock_enhancements.fullbright.enabled"
                                : "skyblock_enhancements.fullbright.disabled");
            }
        }
    }

    /** Returns the {@code FullbrightIntensity} uniform value in {@code [0.0, 1.0]} for the shader path. */
    public static float getShaderIntensity() {
        return shaderIntensity(
                SkyblockEnhancementsConfig.modEnabled && SkyblockEnhancementsConfig.enableFullbright,
                SkyblockEnhancementsConfig.fullbrightUseGamma,
                IrisCompat.isShadersActive(),
                SkyblockEnhancementsConfig.fullbrightStrength);
    }

    /**
     * Runs {@code action} with the gamma override temporarily suppressed so vanilla {@code
     * Options#save()} and Video Settings widgets see the user's real brightness setting.
     */
    public static void runWithoutGammaOverride(Runnable action) {
        suppressGammaOverrideDepth++;
        try {
            action.run();
        } finally {
            suppressGammaOverrideDepth--;
        }
    }

    /** Supplies a value while temporarily suppressing the gamma override. */
    public static <T> T supplyWithoutGammaOverride(Supplier<T> action) {
        suppressGammaOverrideDepth++;
        try {
            return action.get();
        } finally {
            suppressGammaOverrideDepth--;
        }
    }

    /** Returns {@code true} when {@code options.gamma} should be overridden. */
    public static boolean isGammaOverrideActive() {
        return suppressGammaOverrideDepth == 0
                && shouldUseGammaPath(
                        SkyblockEnhancementsConfig.modEnabled && SkyblockEnhancementsConfig.enableFullbright,
                        SkyblockEnhancementsConfig.fullbrightUseGamma,
                        IrisCompat.isShadersActive())
                && clampStrength(SkyblockEnhancementsConfig.fullbrightStrength) > 0.0;
    }

    /**
     * Returns a cached boxed {@link Double} for {@code OptionInstanceMixin} to avoid per-call
     * boxing on {@code OptionInstance#get()}.
     */
    public static Double getGammaOverrideBoxed() {
        double strength = SkyblockEnhancementsConfig.fullbrightStrength;
        if (Double.doubleToRawLongBits(strength) != Double.doubleToRawLongBits(cachedGammaStrength)) {
            cachedGammaStrength = strength;
            cachedGammaBoxed = gammaValue(strength);
        }
        return cachedGammaBoxed;
    }

    static float shaderIntensity(
            boolean enabled, boolean useGamma, boolean irisShadersActive, double strength) {
        if (!enabled || useGamma || irisShadersActive) {
            return 0.0F;
        }
        return (float) (clampStrength(strength) / 100.0);
    }

    static boolean shouldUseGammaPath(
            boolean enabled, boolean useGamma, boolean irisShadersActive) {
        return enabled && (useGamma || irisShadersActive);
    }

    static double gammaValue(double strength) {
        return (clampStrength(strength) / 100.0) * GAMMA_SCALE;
    }

    static double clampStrength(double strength) {
        if (Double.isNaN(strength) || strength <= 0.0) {
            return 0.0;
        }
        return Math.min(strength, 100.0);
    }
}
