package com.github.kd_gaming1.skyblockenhancements.compat;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.hideitemframes.ItemFrameHider;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import com.github.kd_gaming1.skyblockenhancements.feature.missingenchants.MissingEnchants;
import com.github.kd_gaming1.skyblockenhancements.feature.potionoverlay.PotionOverlayRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceTooltip;
import com.github.kd_gaming1.skyblockenhancements.feature.savecursorposition.SaveCursorPosition;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotManager;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotOverlayRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.tooltipscroll.TooltipScroll;
import com.github.kd_gaming1.skyblockenhancements.util.GuiContext;
import org.polyfrost.oneconfig.api.toggle.v1.ModToggle;

public final class OneConfigModToggle implements ModToggle {

    @Override
    public boolean isEnabled() {
        return SkyblockEnhancementsConfig.modEnabled;
    }

    @Override
    public void setEnabled(boolean enabled) {
        SkyblockEnhancementsConfig.modEnabled = enabled;
        SkyblockEnhancementsConfig.write(SkyblockEnhancements.MOD_ID);
        if (!enabled) {
            SlotManager.clearTransientUiState();
            SlotOverlayRenderer.clearCache();
            PotionOverlayRenderer.clearCache();
            TooltipScroll.reset();
            SaveCursorPosition.clear();
            InventoryButtons.clearTransientState();
            MissingEnchants.clearTransientState();
            PriceTooltip.clearCache();
            ItemFrameHider.clearCache();
            GuiContext.clear();
        }
    }
}
