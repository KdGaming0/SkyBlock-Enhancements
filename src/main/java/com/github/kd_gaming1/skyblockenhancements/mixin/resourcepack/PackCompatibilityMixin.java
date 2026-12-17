package com.github.kd_gaming1.skyblockenhancements.mixin.resourcepack;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.resourcepack.PackCompatibilityIndicator;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import net.minecraft.server.packs.repository.PackCompatibility;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla's opaque red incompatible pack banner, hover title overwrite, and blocking
 * confirmation dialog with a subtle translucent row tint, small corner {@code !} indicator, and
 * targeted hover tooltip.
 */
@Mixin(TransferableSelectionList.PackEntry.class)
public abstract class PackCompatibilityMixin {

    @Shadow
    @Final
    private PackSelectionModel.Entry pack;

    @Shadow
    @Final
    protected Minecraft minecraft;

    @Unique
    private static boolean sbe$isPackWarningDisabled() {
        return SkyblockEnhancementsConfig.modEnabled
                && SkyblockEnhancementsConfig.disableResourcePackCompatibilityWarning;
    }

    @WrapOperation(
            method = "extractContent",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V",
                            ordinal = 0))
    private void sbe$softenIncompatibleBackground(
            GuiGraphicsExtractor graphics,
            int x1,
            int y1,
            int x2,
            int y2,
            int color,
            Operation<Void> original) {
        if (sbe$isPackWarningDisabled()) {
            // Shrink by 1px on each side so the subtle tint stays inside the selection border.
            original.call(
                    graphics,
                    x1 + 1,
                    y1 + 1,
                    x2 - 1,
                    y2 - 1,
                    PackCompatibilityIndicator.SUBTLE_TINT_COLOR);
        } else {
            original.call(graphics, x1, y1, x2, y2, color);
        }
    }

    @ModifyExpressionValue(
            method = "extractContent",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/packs/repository/PackCompatibility;isCompatible()Z",
                            ordinal = 1))
    private boolean sbe$keepPackTitleOnHover(boolean original) {
        return original || sbe$isPackWarningDisabled();
    }

    @ModifyExpressionValue(
            method = "handlePackSelection",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/packs/repository/PackCompatibility;isCompatible()Z"))
    private boolean sbe$skipConfirmationDialog(boolean original) {
        return original || sbe$isPackWarningDisabled();
    }

    @Inject(method = "extractContent", at = @At("TAIL"))
    //? if >=26.4 {
    private void sbe$renderSubtleCompatibilityBadge(
            GuiGraphicsExtractor graphics,
            boolean isHovering,
            CallbackInfo ci) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
    //?} else {
    /*private void sbe$renderSubtleCompatibilityBadge(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            boolean isHovering,
            float partialTick,
            CallbackInfo ci) {
    *///?}
        if (!sbe$isPackWarningDisabled()) {
            return;
        }
        PackCompatibility compatibility = this.pack.getCompatibility();
        if (compatibility.isCompatible()) {
            return;
        }
        TransferableSelectionList.Entry self = (TransferableSelectionList.Entry) (Object) this;
        PackCompatibilityIndicator.renderBadgeAndTooltip(
                graphics,
                this.minecraft.font,
                compatibility,
                self.getContentRight(),
                self.getContentBottom(),
                mouseX,
                mouseY,
                isHovering);
    }
}
