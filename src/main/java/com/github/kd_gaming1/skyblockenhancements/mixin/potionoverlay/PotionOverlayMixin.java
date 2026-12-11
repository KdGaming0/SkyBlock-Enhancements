package com.github.kd_gaming1.skyblockenhancements.mixin.potionoverlay;

import com.github.kd_gaming1.skyblockenhancements.feature.potionoverlay.PotionOverlayRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws enabled/disabled overlays over toggleable slots in Hypixel SkyBlock's
 * "Toggle Potion Effects" and "Personal Compactor" container GUIs.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class PotionOverlayMixin {

    @Inject(method = "extractSlot", at = @At("TAIL"))
    private void sbe$renderPotionOverlay(
            GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        PotionOverlayRenderer.render(graphics, (AbstractContainerScreen<?>) (Object) this, slot);
    }
}
