package com.github.kd_gaming1.skyblockenhancements.mixin.hideitemframes;

import com.github.kd_gaming1.skyblockenhancements.feature.hideitemframes.ItemFrameHider;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Skips building the item frame block model in {@link ItemFrameRenderer#extractRenderState} when
 * hiding item frames, keeping the displayed item visible with zero wasted model resolution.
 */
@Mixin(ItemFrameRenderer.class)
public abstract class HideItemFrameMixin {

    @WrapOperation(
            method =
                    "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/block/BlockModelResolver;updateForItemFrame(Lnet/minecraft/client/renderer/block/BlockModelRenderState;ZZ)V"))
    private void sbe$hideItemFrame(
            BlockModelResolver resolver,
            BlockModelRenderState frameModel,
            boolean isGlowFrame,
            boolean hasMap,
            Operation<Void> original,
            @Local(argsOnly = true) ItemFrame entity) {
        if (ItemFrameHider.shouldHideFrame(entity)) {
            frameModel.clear();
            return;
        }
        original.call(resolver, frameModel, isGlowFrame, hasMap);
    }
}
