package com.github.kd_gaming1.skyblockenhancements.mixin.potionoverlay;

import com.github.kd_gaming1.skyblockenhancements.feature.potionoverlay.PotionOverlayRenderer;
//? if >=26.4 {
import java.util.List;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
//?}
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

    //? if >=26.4 {
    @Shadow @Final private List<SlotGroup> slotGroups;

    @Inject(method = "extractSlots", at = @At("TAIL"))
    private void sbe$renderPotionOverlay(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (!PotionOverlayRenderer.shouldRender(screen)) {
            return;
        }
        for (int g = 0, groupCount = this.slotGroups.size(); g < groupCount; g++) {
            List<SlotWidget> children = this.slotGroups.get(g).children();
            for (int w = 0, childCount = children.size(); w < childCount; w++) {
                SlotWidget widget = children.get(w);
                Slot slot = widget.slot();
                if (!slot.isActive()) {
                    continue;
                }
                PotionOverlayRenderer.renderVerified(
                        graphics, screen, slot, widget.getX() + 1, widget.getY() + 1);
            }
        }
    }
    //?} else {
    /*@Inject(method = "extractSlot", at = @At("TAIL"))
    private void sbe$renderPotionOverlay(
            GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        PotionOverlayRenderer.render(graphics, (AbstractContainerScreen<?>) (Object) this, slot);
    }
    *///?}
}
