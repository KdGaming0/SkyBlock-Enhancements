package com.github.kd_gaming1.skyblockenhancements.mixin.dropguard;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.dropguard.DropGuard;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks the in-world drop key ({@code Q}) from throwing a protected SkyBlock item.
 *
 * <p>Uses priority {@code 1100} so {@code PlayerDropLockMixin} (priority {@code 1000}) cancels
 * locked hotbar slots silently before Drop Guard plays feedback or counts a triple-drop press.
 */
@Mixin(value = MultiPlayerGameMode.class, priority = 1100)
public class PlayerItemDropGuardMixin {

    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void sbe$guardRareDrop(LocalPlayer player, boolean all, CallbackInfo ci) {
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.enableRarityDropGuard
                || !HypixelLocationState.isOnSkyblock()) {
            return;
        }
        String context = "q:" + player.getInventory().getSelectedSlot();
        if (DropGuard.shouldBlockDrop(player.getMainHandItem(), context)) {
            ci.cancel();
        }
    }
}
