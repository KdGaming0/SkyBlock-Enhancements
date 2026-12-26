package com.github.kd_gaming1.skyblockenhancements.mixin.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotManager;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotOverlayRenderer;
//? if >=26.4 {
import java.util.List;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
//?}
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders slot lock tints, padlocks, bind outlines, connecting lines, and live bind-preview lines
 * on {@link AbstractContainerScreen}, and stashes the hovered slot each frame for tap-to-lock.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class SlotOverlayMixin {

    @Shadow @Final protected AbstractContainerMenu menu;
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    //? if >=26.4 {
    @Shadow @Final private List<SlotGroup> slotGroups;

    @Shadow
    protected abstract SlotWidget getHoveredSlot();

    @Inject(method = "extractSlots", at = @At("TAIL"))
    private void sbe$renderSlotOverlays(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        boolean inInventory = (Object) this instanceof InventoryScreen;
        if (!SlotOverlayRenderer.prepareSlotFrame(inInventory)) {
            return;
        }
        SlotWidget hoveredWidget = getHoveredSlot();
        Slot hovered = hoveredWidget != null ? hoveredWidget.slot() : null;
        for (int g = 0, groupCount = this.slotGroups.size(); g < groupCount; g++) {
            List<SlotWidget> children = this.slotGroups.get(g).children();
            for (int w = 0, childCount = children.size(); w < childCount; w++) {
                SlotWidget widget = children.get(w);
                Slot slot = widget.slot();
                if (!slot.isActive()) {
                    continue;
                }
                SlotOverlayRenderer.renderPreparedSlot(
                        graphics, slot, hovered, widget.getX() + 1, widget.getY() + 1);
            }
        }
    }

    @Inject(method = "extractContents", at = @At("TAIL"))
    private void sbe$renderLines(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (!SlotManager.isEnabled()) {
            return;
        }
        SlotWidget hoveredWidget = getHoveredSlot();
        Slot hovered = hoveredWidget != null ? hoveredWidget.slot() : null;
        SlotManager.setHoveredSlot(hovered);
        if ((Object) this instanceof InventoryScreen) {
            SlotOverlayRenderer.renderLines(
                    graphics, leftPos, topPos, graphics.mouseX(), graphics.mouseY(), hovered, menu.slots);
        }
    }
    //?} else {
    /*@Shadow protected Slot hoveredSlot;

    @Inject(
            method = "extractSlot",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
                    shift = At.Shift.BEFORE))
    private void sbe$renderSlotDecorations(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        SlotOverlayRenderer.renderSlotDecorations(
                graphics, slot, this.hoveredSlot, (Object) this instanceof InventoryScreen);
    }

    @Inject(method = "extractSlot", at = @At("TAIL"))
    private void sbe$renderLock(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        SlotOverlayRenderer.renderLock(graphics, slot);
    }

    @Inject(method = "extractContents", at = @At("TAIL"))
    private void sbe$renderLines(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        if (!SlotManager.isEnabled()) {
            return;
        }
        SlotManager.setHoveredSlot(this.hoveredSlot);
        if ((Object) this instanceof InventoryScreen) {
            SlotOverlayRenderer.renderLines(graphics, leftPos, topPos, mouseX, mouseY, this.hoveredSlot, menu.slots);
        }
    }
    *///?}
}
