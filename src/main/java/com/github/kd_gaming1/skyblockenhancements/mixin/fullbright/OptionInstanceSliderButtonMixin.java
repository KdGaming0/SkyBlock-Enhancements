package com.github.kd_gaming1.skyblockenhancements.mixin.fullbright;

import com.github.kd_gaming1.skyblockenhancements.feature.fullbright.Fullbright;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Suppresses Fullbright's gamma override while {@link OptionInstance.OptionInstanceSliderButton}
 * synchronizes or resets its displayed slider value in Video Settings.
 */
@Mixin(OptionInstance.OptionInstanceSliderButton.class)
public class OptionInstanceSliderButtonMixin {

    @WrapMethod(method = "applyUnsavedValue")
    private void skyblockenhancements$preserveVanillaGammaOnApply(Operation<Void> original) {
        Fullbright.runWithoutGammaOverride(original::call);
    }

    @WrapMethod(method = "resetValue")
    private void skyblockenhancements$preserveVanillaGammaOnReset(Operation<Void> original) {
        Fullbright.runWithoutGammaOverride(original::call);
    }
}
