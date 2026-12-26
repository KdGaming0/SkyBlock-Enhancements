package com.github.kd_gaming1.skyblockenhancements.mixin.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AbstractContainerScreen.class, priority = 950)
public abstract class InventoryButtonsScreenMixin {

    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow @Final protected int imageWidth;
    @Shadow @Final protected int imageHeight;
    @Shadow private boolean skipNextRelease;

    @Unique
    private int sbe$swallowedButton = -1;

    //? if >=26.4 {
    @Inject(method = "extractContents", at = @At("TAIL"))
    private void sbe$renderInventoryButtons(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        InventoryButtons.render(
                (AbstractContainerScreen<?>) (Object) this,
                graphics,
                leftPos,
                topPos,
                imageWidth,
                imageHeight,
                graphics.mouseX(),
                graphics.mouseY());
    }
    //?} else {
    /*@Inject(method = "extractContents", at = @At("TAIL"))
    private void sbe$renderInventoryButtons(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        InventoryButtons.render(
                (AbstractContainerScreen<?>) (Object) this,
                graphics,
                leftPos,
                topPos,
                imageWidth,
                imageHeight,
                mouseX,
                mouseY);
    }
    *///?}

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void sbe$onInventoryButtonClick(
            MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        this.sbe$swallowedButton = -1;
        if (!InventoryButtons.isEnabled()) {
            return;
        }
        boolean consumed = InventoryButtons.handleClick(
                (AbstractContainerScreen<?>) (Object) this,
                leftPos,
                topPos,
                imageWidth,
                imageHeight,
                event);
        if (consumed) {
            if (Minecraft.getInstance().gui.screen() == (Object) this) {
                this.skipNextRelease = true;
                this.sbe$swallowedButton = event.button();
            } else {
                this.skipNextRelease = false;
                this.sbe$swallowedButton = -1;
            }
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void sbe$onInventoryButtonRelease(
            MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (this.sbe$swallowedButton == event.button()) {
            this.sbe$swallowedButton = -1;
            this.skipNextRelease = false;
            cir.setReturnValue(true);
        }
    }
}
