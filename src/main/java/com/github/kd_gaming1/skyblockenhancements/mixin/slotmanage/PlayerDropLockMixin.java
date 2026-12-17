package com.github.kd_gaming1.skyblockenhancements.mixin.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotManager;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks the in-world drop key ({@code Q}) on locked hotbar slots according to
 * {@link SkyblockEnhancementsConfig#dropLockedItemsWithQ}.
 */
@Mixin(MultiPlayerGameMode.class)
public class PlayerDropLockMixin {

    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void sbe$blockLockedDrop(LocalPlayer player, boolean all, CallbackInfo ci) {
        if (!SkyblockEnhancementsConfig.modEnabled || !SkyblockEnhancementsConfig.enableSlotLocking) {
            return;
        }
        if (SlotManager.isLocked(player.getInventory().getSelectedSlot())
                && !SlotManager.isDropKeyAllowedForLocked()) {
            ci.cancel();
        }
    }
}
