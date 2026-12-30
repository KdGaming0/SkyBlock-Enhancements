package com.github.kd_gaming1.skyblockenhancements.mixin.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotManager;
import com.mojang.blaze3d.platform.InputConstants;
//? if >=26.4 {
import net.minecraft.client.gui.components.inventory.SlotWidget;
//?}
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Handles click-time slot locking and binding on {@link AbstractContainerScreen}.
 *
 * <p>Bound swaps emit exactly one vanilla {@link ContainerInput#SWAP} packet (identical to
 * pressing a hotbar number key while hovering the inventory slot).
 */
@Mixin(AbstractContainerScreen.class)
public abstract class SlotManageMixin {

    @Shadow @Final protected AbstractContainerMenu menu;

    @Unique
    private boolean sbe$performingBoundSwap;

    //? if >=26.4 {
    @Shadow
    protected abstract SlotWidget getHoveredSlot();

    @Shadow
    protected abstract void slotClicked(SlotWidget slotWidget, int slotId, int buttonNum, ContainerInput containerInput);

    @Unique
    private Slot sbe$hoveredSlot(double x, double y) {
        SlotWidget widget = getHoveredSlot();
        return widget != null ? widget.slot() : null;
    }
    //?} else {
    /*@Shadow
    private Slot getHoveredSlot(double x, double y) {
        return null;
    }

    @Shadow
    protected abstract void slotClicked(Slot slot, int slotId, int buttonNum, ContainerInput containerInput);

    @Unique
    private Slot sbe$hoveredSlot(double x, double y) {
        return getHoveredSlot(x, y);
    }
    *///?}

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void sbe$onMouseClicked(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (!SkyblockEnhancementsConfig.modEnabled) {
            return;
        }
        boolean lockEnabled = SkyblockEnhancementsConfig.enableSlotLocking;
        boolean bindEnabled = SkyblockEnhancementsConfig.enableSlotBinding;
        if (!lockEnabled && !bindEnabled) {
            return;
        }

        boolean inInventory = (Object) this instanceof InventoryScreen;

        if (SlotManager.isEditKeyDown()) {
            if (inInventory && bindEnabled) {
                SlotManager.notifyEditModeClick();
                Slot slot = sbe$hoveredSlot(event.x(), event.y());
                if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                    SlotManager.beginBindPress(slot);
                } else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && slot != null) {
                    SlotManager.unbindSlot(slot);
                }
                cir.setReturnValue(true);
                return;
            }
        }

        if (!inInventory || !bindEnabled || !event.hasShiftDown()) {
            return;
        }
        Slot slot = sbe$hoveredSlot(event.x(), event.y());
        if (slot == null || !(slot.container instanceof Inventory)) {
            return;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (!menu.getCarried().isEmpty()) {
                return;
            }
            int containerSlot = slot.getContainerSlot();
            Integer hotbarButton = SlotManager.getBinding(containerSlot);
            Slot source = slot;
            if (hotbarButton == null) {
                Integer sourceSlot = SlotManager.getSourceBoundToHotbar(containerSlot);
                if (sourceSlot != null) {
                    source = SlotManager.findInventorySlot(menu.slots, sourceSlot);
                    hotbarButton = containerSlot;
                }
            }
            if (hotbarButton == null || source == null) {
                return;
            }
            sbe$performingBoundSwap = true;
            try {
                //? if >=26.4 {
                slotClicked(null, source.index, hotbarButton, ContainerInput.SWAP);
                //?} else {
                /*slotClicked(source, source.index, hotbarButton, ContainerInput.SWAP);
                *///?}
            } finally {
                sbe$performingBoundSwap = false;
            }
            SlotManager.onSwapped(source.getContainerSlot());
            cir.setReturnValue(true);
        } else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (SlotManager.unbindSlot(slot)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void sbe$onMouseReleased(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (!SkyblockEnhancementsConfig.modEnabled) {
            return;
        }
        boolean lockEnabled = SkyblockEnhancementsConfig.enableSlotLocking;
        boolean bindEnabled = SkyblockEnhancementsConfig.enableSlotBinding;
        if (!lockEnabled && !bindEnabled) {
            return;
        }
        boolean swallowedPress = SlotManager.hasSwallowedEditPress();
        if (!swallowedPress) {
            return;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (bindEnabled && (Object) this instanceof InventoryScreen) {
                SlotManager.finishBindRelease(sbe$hoveredSlot(event.x(), event.y()));
            } else {
                SlotManager.finishBindRelease(null);
            }
            cir.setReturnValue(true);
        }
    }

    //? if >=26.4 {
    @Inject(
            method = "slotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void sbe$blockLockedSlot(SlotWidget slotWidget, int slotId, int buttonNum, ContainerInput containerInput, CallbackInfo ci) {
        Slot slot = slotWidget != null ? slotWidget.slot() : null;
    //?} else {
    /*@Inject(
            method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void sbe$blockLockedSlot(Slot slot, int slotId, int buttonNum, ContainerInput containerInput, CallbackInfo ci) {
    *///?}
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.enableSlotLocking
                || sbe$performingBoundSwap) {
            return;
        }
        if (slot == null && slotId >= 0 && slotId < menu.slots.size()) {
            slot = menu.slots.get(slotId);
        }
        if (slot != null && slot.container instanceof Inventory && SlotManager.isLocked(slot.getContainerSlot())) {
            ci.cancel();
            return;
        }
        if (containerInput == ContainerInput.SWAP && SlotManager.isLocked(buttonNum)) {
            ci.cancel();
            return;
        }
        if (containerInput == ContainerInput.PICKUP_ALL && sbe$pickupAllTouchesLockedSlot()) {
            ci.cancel();
        }
    }

    @Unique
    private boolean sbe$pickupAllTouchesLockedSlot() {
        var carried = menu.getCarried();
        if (carried.isEmpty()) {
            return false;
        }
        for (Slot s : menu.slots) {
            if (s.container instanceof Inventory
                    && SlotManager.isLocked(s.getContainerSlot())
                    && !s.getItem().isEmpty()
                    && ItemStack.isSameItemSameComponents(carried, s.getItem())) {
                return true;
            }
        }
        return false;
    }
}
