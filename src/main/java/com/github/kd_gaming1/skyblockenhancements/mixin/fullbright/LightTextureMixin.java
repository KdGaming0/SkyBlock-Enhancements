package com.github.kd_gaming1.skyblockenhancements.mixin.fullbright;

import com.github.kd_gaming1.skyblockenhancements.feature.fullbright.Fullbright;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.Std140Builder;
import net.minecraft.client.renderer.Lightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Appends the {@code FullbrightIntensity} float uniform consumed by the shipped {@code
 * lightmap.fsh} into {@link Lightmap}'s std140 UBO.
 *
 * <p>Vanilla writes six floats followed by four vec3s; std140 pads the float region to a 16-byte
 * boundary before the first vec3, so a seventh float fits in the existing padding without changing
 * {@code LIGHTMAP_UBO_SIZE}.
 */
@Mixin(Lightmap.class)
public class LightTextureMixin {

    @WrapOperation(
            method = "render",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
                            ordinal = 5))
    private Std140Builder skyblockenhancements$appendFullbrightIntensity(
            Std140Builder builder, float vanillaBrightness, Operation<Std140Builder> original) {
        Std140Builder result = original.call(builder, vanillaBrightness);
        return result.putFloat(Fullbright.getShaderIntensity());
    }
}
