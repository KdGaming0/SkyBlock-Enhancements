package com.github.kd_gaming1.skyblockenhancements.mixin.fullbright;

import com.github.kd_gaming1.skyblockenhancements.feature.fullbright.Fullbright;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Suppresses Fullbright's gamma override while {@link Options#save()} serializes {@code
 * options.txt} so vanilla's {@code UnitDouble} codec writes the user's real brightness value
 * instead of failing on the overridden gamma.
 */
@Mixin(Options.class)
public class OptionsSaveMixin {

    @WrapMethod(method = "save")
    private void skyblockenhancements$preserveVanillaGammaOnSave(Operation<Void> original) {
        Fullbright.runWithoutGammaOverride(original::call);
    }
}
