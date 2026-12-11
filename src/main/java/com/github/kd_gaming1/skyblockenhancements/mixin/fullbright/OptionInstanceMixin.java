package com.github.kd_gaming1.skyblockenhancements.mixin.fullbright;

import com.github.kd_gaming1.skyblockenhancements.feature.fullbright.Fullbright;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gamma fallback path for Fullbright: overrides {@code options.gamma} when Iris shaders are active
 * or when {@code fullbrightUseGamma} is enabled.
 */
@Mixin(OptionInstance.class)
public class OptionInstanceMixin<T> {

    @Shadow @Final private Component caption;

    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    @SuppressWarnings("unchecked")
    private void skyblockenhancements$overrideGamma(CallbackInfoReturnable<T> cir) {
        if (!Fullbright.isGammaOverrideActive()) {
            return;
        }
        if (!(caption.getContents() instanceof TranslatableContents tc)
                || !tc.getKey().equals("options.gamma")) {
            return;
        }
        cir.setReturnValue((T) Double.valueOf(Fullbright.getGammaOverride()));
    }
}
