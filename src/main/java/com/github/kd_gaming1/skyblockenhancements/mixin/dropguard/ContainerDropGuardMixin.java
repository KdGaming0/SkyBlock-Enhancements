package com.github.kd_gaming1.skyblockenhancements.mixin.dropguard;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.dropguard.DropGuard;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
//? if >=26.4 {
import net.minecraft.client.gui.components.inventory.SlotWidget;
//?}
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks container GUI drop paths for protected SkyBlock items:
 * <ul>
 *   <li>Hovering a slot and pressing the drop key ({@link ContainerInput#THROW}).</li>
 *   <li>Dropping the carried cursor stack outside the window ({@code slotId == -999} with
 *       {@link ContainerInput#PICKUP} or {@link ContainerInput#THROW}), gated by
 *       {@link SkyblockEnhancementsConfig#rarityDropGuardBlockOutsideDrop}.</li>
 * </ul>
 *
 * <p>Uses priority {@code 1100} so {@code SlotManageMixin} (priority {@code 1000}) cancels
 * locked slots silently before Drop Guard runs.
 */
@Mixin(value = AbstractContainerScreen.class, priority = 1100)
public abstract class ContainerDropGuardMixin {

    @Shadow @Final protected AbstractContainerMenu menu;

    //? if >=26.4 {
    @Inject(
            method = "slotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void sbe$guardRareDrop(SlotWidget slotWidget, int slotId, int buttonNum, ContainerInput containerInput, CallbackInfo ci) {
        Slot slot = slotWidget != null ? slotWidget.slot() : null;
    //?} else {
    /*@Inject(
            method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void sbe$guardRareDrop(Slot slot, int slotId, int buttonNum, ContainerInput containerInput, CallbackInfo ci) {
    *///?}
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.enableRarityDropGuard
                || !HypixelLocationState.isOnSkyblock()) {
            return;
        }
        if (slot == null && slotId >= 0 && slotId < menu.slots.size()) {
            slot = menu.slots.get(slotId);
        }
        ItemStack stack;
        String context;
        if (slotId == -999) {
            if (containerInput != ContainerInput.PICKUP && containerInput != ContainerInput.THROW) {
                return;
            }
            if (!SkyblockEnhancementsConfig.rarityDropGuardBlockOutsideDrop) {
                return;
            }
            stack = menu.getCarried();
            context = "cursor";
        } else if (containerInput == ContainerInput.THROW && slot != null) {
            stack = slot.getItem();
            context = "slot" + slotId;
        } else {
            return;
        }

        if (DropGuard.shouldBlockDrop(stack, context)) {
            ci.cancel();
        }
    }
}
