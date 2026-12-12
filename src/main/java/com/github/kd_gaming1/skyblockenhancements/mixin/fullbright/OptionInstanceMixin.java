package com.github.kd_gaming1.skyblockenhancements.mixin.fullbright;

import com.github.kd_gaming1.skyblockenhancements.feature.fullbright.Fullbright;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gamma fallback path for Fullbright: overrides {@code options.gamma} when Iris shaders are active
 * or when {@code fullbrightUseGamma} is enabled.
 */
@Mixin(OptionInstance.class)
public class OptionInstanceMixin<T> {

    @Shadow @Final private Component caption;
    @Unique private boolean sbe$isGamma;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void skyblockenhancements$cacheIsGamma(CallbackInfo ci) {
        this.sbe$isGamma =
                this.caption.getContents() instanceof TranslatableContents tc
                        && "options.gamma".equals(tc.getKey());
    }

    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    @SuppressWarnings("unchecked")
    private void skyblockenhancements$overrideGamma(CallbackInfoReturnable<T> cir) {
        if (this.sbe$isGamma && Fullbright.isGammaOverrideActive()) {
            cir.setReturnValue((T) Fullbright.getGammaOverrideBoxed());
        }
    }
}
