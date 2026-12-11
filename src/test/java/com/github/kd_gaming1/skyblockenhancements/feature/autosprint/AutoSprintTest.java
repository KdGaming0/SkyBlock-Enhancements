package com.github.kd_gaming1.skyblockenhancements.feature.autosprint;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AutoSprintTest {

    @Test
    void preservesManualSprintInputRegardlessOfConfig() {
        assertTrue(AutoSprint.shouldSupplySprint(true, false, false, false, true, true));
    }

    @Test
    void activatesOnSkyblockWithNoScreenOpen() {
        assertTrue(AutoSprint.shouldSupplySprint(false, true, true, true, false, false));
        assertTrue(AutoSprint.shouldSupplySprint(false, true, true, true, true, false));
    }

    @Test
    void respectsDisabledConfigOutsideSkyblockAndOpenScreens() {
        assertFalse(AutoSprint.shouldSupplySprint(false, false, true, true, false, false));
        assertFalse(AutoSprint.shouldSupplySprint(false, true, false, true, false, false));
        assertFalse(AutoSprint.shouldSupplySprint(false, true, true, true, false, true));
    }

    @Test
    void respectsAutoSprintInWaterSetting() {
        assertFalse(AutoSprint.shouldSupplySprint(false, true, true, false, true, false));
        assertTrue(AutoSprint.shouldSupplySprint(false, true, true, false, false, false));
    }
}
