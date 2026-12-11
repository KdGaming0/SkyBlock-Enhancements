package com.github.kd_gaming1.skyblockenhancements.mixin.util;

import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Supports custom durations and anti-overwrite pinning for {@link HudFeedback#showPinnedOverlay}
 * so SkyBlock's frequent action-bar stat updates do not immediately hide mod warnings.
 */
@Mixin(Hud.class)
public class HudOverlayMixin {

    @Shadow
    private int overlayMessageTime;

    @Inject(method = "setOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void sbe$preservePinnedOverlay(Component message, boolean animateColor, CallbackInfo ci) {
        if (HudFeedback.shouldBlockExternalOverlay(this.overlayMessageTime)) {
            ci.cancel();
        }
    }

    @Inject(method = "setOverlayMessage", at = @At("TAIL"))
    private void sbe$applyCustomOverlayDuration(Component message, boolean animateColor, CallbackInfo ci) {
        int customTicks = HudFeedback.consumePendingOverlayTicks();
        if (customTicks >= 0) {
            this.overlayMessageTime = customTicks;
        }
    }
}
