package com.github.kd_gaming1.skyblockenhancements.feature.fullbright;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import org.junit.jupiter.api.Test;

class FullbrightTest {

    @Test
    void shaderIntensity_usesNormalizedStrengthWhenShaderPathActive() {
        assertEquals(0.0F, Fullbright.shaderIntensity(true, false, false, 0.0), 1e-6F);
        assertEquals(0.5F, Fullbright.shaderIntensity(true, false, false, 50.0), 1e-6F);
        assertEquals(1.0F, Fullbright.shaderIntensity(true, false, false, 100.0), 1e-6F);
    }

    @Test
    void shaderIntensity_returnsZeroWhenDisabledOrUsingGammaOrIris() {
        assertEquals(0.0F, Fullbright.shaderIntensity(false, false, false, 100.0), 1e-6F);
        assertEquals(0.0F, Fullbright.shaderIntensity(true, true, false, 100.0), 1e-6F);
        assertEquals(0.0F, Fullbright.shaderIntensity(true, false, true, 100.0), 1e-6F);
    }

    @Test
    void shouldUseGammaPath_onlyWhenEnabledAndGammaOrIris() {
        assertFalse(Fullbright.shouldUseGammaPath(false, true, true));
        assertFalse(Fullbright.shouldUseGammaPath(true, false, false));
        assertTrue(Fullbright.shouldUseGammaPath(true, true, false));
        assertTrue(Fullbright.shouldUseGammaPath(true, false, true));
        assertTrue(Fullbright.shouldUseGammaPath(true, true, true));
    }

    @Test
    void gammaValue_scalesStrengthToGammaScale() {
        assertEquals(0.0, Fullbright.gammaValue(0.0), 1e-9);
        assertEquals(7.5, Fullbright.gammaValue(50.0), 1e-9);
        assertEquals(Fullbright.GAMMA_SCALE, Fullbright.gammaValue(100.0), 1e-9);
    }

    @Test
    void clampStrength_boundsOutOfRangeAndNaN() {
        assertEquals(0.0, Fullbright.clampStrength(-25.0), 1e-9);
        assertEquals(0.0, Fullbright.clampStrength(Double.NaN), 1e-9);
        assertEquals(100.0, Fullbright.clampStrength(250.0), 1e-9);
        assertEquals(1.0F, Fullbright.shaderIntensity(true, false, false, 150.0), 1e-6F);
        assertEquals(0.0, Fullbright.gammaValue(-10.0), 1e-9);
    }

    @Test
    void runWithoutGammaOverride_suppressesTemporarilyAndRestoresOnException() {
        boolean prevEnabled = SkyblockEnhancementsConfig.enableFullbright;
        boolean prevGamma = SkyblockEnhancementsConfig.fullbrightUseGamma;
        try {
            SkyblockEnhancementsConfig.enableFullbright = true;
            SkyblockEnhancementsConfig.fullbrightUseGamma = true;
            assertTrue(Fullbright.isGammaOverrideActive());

            Fullbright.runWithoutGammaOverride(() -> assertFalse(Fullbright.isGammaOverrideActive()));
            assertTrue(Fullbright.isGammaOverrideActive());

            assertThrows(
                    IllegalStateException.class,
                    () ->
                            Fullbright.runWithoutGammaOverride(
                                    () -> {
                                        assertFalse(Fullbright.isGammaOverrideActive());
                                        throw new IllegalStateException("boom");
                                    }));
            assertTrue(Fullbright.isGammaOverrideActive());

            SkyblockEnhancementsConfig.fullbrightStrength = 0.0;
            assertFalse(Fullbright.isGammaOverrideActive());
            SkyblockEnhancementsConfig.fullbrightStrength = 100.0;

            assertEquals("ok", Fullbright.supplyWithoutGammaOverride(() -> {
                assertFalse(Fullbright.isGammaOverrideActive());
                return "ok";
            }));
            assertTrue(Fullbright.isGammaOverrideActive());
        } finally {
            SkyblockEnhancementsConfig.enableFullbright = prevEnabled;
            SkyblockEnhancementsConfig.fullbrightUseGamma = prevGamma;
            SkyblockEnhancementsConfig.fullbrightStrength = 100.0;
        }
    }
}
