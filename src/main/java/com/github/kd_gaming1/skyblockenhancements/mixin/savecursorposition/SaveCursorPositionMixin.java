package com.github.kd_gaming1.skyblockenhancements.mixin.savecursorposition;

import com.github.kd_gaming1.skyblockenhancements.feature.savecursorposition.CursorPositionTracker.CursorPosition;
import com.github.kd_gaming1.skyblockenhancements.feature.savecursorposition.SaveCursorPosition;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks {@link MouseHandler#grabMouse()} and {@link MouseHandler#releaseMouse()} to save and
 * restore cursor coordinates across container screen transitions.
 */
@Mixin(MouseHandler.class)
public class SaveCursorPositionMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private double xpos;

    @Shadow
    private double ypos;

    /** Saves the cursor position and window center right before vanilla re-centers on grab. */
    @Inject(
            method = "grabMouse",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/MouseHandler;mouseGrabbed:Z",
                    opcode = Opcodes.PUTFIELD))
    private void sbe$saveCursorOnGrab(CallbackInfo ci) {
        Window window = this.minecraft.getWindow();
        SaveCursorPosition.onGrabMouse(
                this.xpos, this.ypos,
                window.getScreenWidth() / 2.0, window.getScreenHeight() / 2.0);
    }

    /**
     * Replaces the centered {@code xpos}/{@code ypos} with the saved coordinates immediately before
     * vanilla passes them to {@code InputConstants.releaseMouse(Window, double, double)}.
     */
    @Inject(
            method = "releaseMouse",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/MouseHandler;ypos:D",
                    opcode = Opcodes.PUTFIELD,
                    shift = At.Shift.AFTER))
    private void sbe$restoreCursorOnRelease(CallbackInfo ci) {
        CursorPosition position = SaveCursorPosition.onReleaseMouse(
                this.xpos, this.ypos, this.minecraft.gui.screen());
        if (position != null) {
            this.xpos = position.x();
            this.ypos = position.y();
        }
    }
}
