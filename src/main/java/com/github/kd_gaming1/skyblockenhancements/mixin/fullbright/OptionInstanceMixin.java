package com.github.kd_gaming1.skyblockenhancements.mixin.fullbright;

import com.github.kd_gaming1.skyblockenhancements.feature.fullbright.Fullbright;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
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
 * or when {@code fullbrightUseGamma} is enabled, while preserving the player's vanilla brightness
 * in Video Settings widgets and never lowering gamma below the vanilla setting.
 */
@Mixin(OptionInstance.class)
public class OptionInstanceMixin<T> {

    @Shadow @Final private Component caption;
    @Shadow private T value;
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
            Double override = Fullbright.getGammaOverrideBoxed();
            if (!(this.value instanceof Double vanilla) || override > vanilla) {
                cir.setReturnValue((T) override);
            }
        }
    }

    @WrapMethod(
            method =
                    "createButton(Lnet/minecraft/client/Options;IIILnet/minecraft/client/OptionInstance$ValueUpdateListener;)Lnet/minecraft/client/gui/components/AbstractWidget;")
    private AbstractWidget skyblockenhancements$preserveVanillaGammaInSlider(
            Options options,
            int x,
            int y,
            int width,
            OptionInstance.ValueUpdateListener<? super T> onValueChanged,
            Operation<AbstractWidget> original) {
        if (!this.sbe$isGamma) {
            return original.call(options, x, y, width, onValueChanged);
        }
        return Fullbright.supplyWithoutGammaOverride(
                () -> original.call(options, x, y, width, onValueChanged));
    }
}
