package com.github.kd_gaming1.skyblockenhancements.mixin.hideitemframes;

import com.github.kd_gaming1.skyblockenhancements.feature.hideitemframes.ItemFrameHider;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Clears the item frame block model from {@link ItemFrameRenderState} when hiding item frames,
 * keeping the displayed item visible.
 */
@Mixin(ItemFrameRenderer.class)
public abstract class HideItemFrameMixin {

    @Inject(
            method =
                    "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V",
            at = @At("RETURN"))
    private void sbe$hideItemFrame(
            ItemFrame entity,
            ItemFrameRenderState state,
            float partialTick,
            CallbackInfo ci) {
        ItemFrameHider.maybeHideFrame(entity, state);
    }
}
