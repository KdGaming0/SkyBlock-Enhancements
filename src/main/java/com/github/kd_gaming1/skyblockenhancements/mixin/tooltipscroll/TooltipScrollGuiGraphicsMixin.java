package com.github.kd_gaming1.skyblockenhancements.mixin.tooltipscroll;

import com.github.kd_gaming1.skyblockenhancements.feature.tooltipscroll.TooltipScroll;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Integrates {@link TooltipScroll} into vanilla tooltip extraction:
 * <ol>
 *   <li>Tracks hover identity at method entry.</li>
 *   <li>Adjusts tooltip positioning (preserving custom positioners) and updates scroll bounds.</li>
 *   <li>Translates {@link #pose} immediately after vanilla's own {@code pushMatrix()} so vanilla's
 *       matching {@code popMatrix()} always restores the matrix cleanly.</li>
 * </ol>
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class TooltipScrollGuiGraphicsMixin {

    @Shadow @Final private Matrix3x2fStack pose;

    //? if >=26.4 {
    @Inject(
            method = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;I)V",
            at = @At("HEAD")
    )
    private void skyblockenhancements$onTooltipHead(
            Font font,
            List<ClientTooltipComponent> components,
            int x,
            int y,
            ClientTooltipPositioner positioner,
            Identifier style,
            int firstLineExtraSpace,
            CallbackInfo ci) {
        TooltipScroll.onTooltipHead(components, x, y);
    }

    @WrapOperation(
            method = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;positionTooltip(IIIIII)Lorg/joml/Vector2ic;"
            )
    )
    private Vector2ic skyblockenhancements$wrapPositioner(
            ClientTooltipPositioner positioner,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            int tooltipWidth,
            int tooltipHeight,
            Operation<Vector2ic> original) {
        Vector2ic basePos = original.call(
                positioner, screenWidth, screenHeight, mouseX, mouseY, tooltipWidth, tooltipHeight);
        return TooltipScroll.adjustPositionAndUpdate(
                basePos, screenWidth, screenHeight, tooltipWidth, tooltipHeight);
    }

    @Inject(
            method = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/joml/Matrix3x2fStack;pushMatrix()Lorg/joml/Matrix3x2fStack;",
                    shift = At.Shift.AFTER
            )
    )
    private void skyblockenhancements$applyScrollOffset(
            Font font,
            List<ClientTooltipComponent> components,
            int x,
            int y,
            ClientTooltipPositioner positioner,
            Identifier style,
            int firstLineExtraSpace,
            CallbackInfo ci) {
        if (!components.isEmpty()) {
            TooltipScroll.applyScrollOffset(pose);
        }
    }
    //?} else {
    /*@Inject(
            method = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;Z)V",
            at = @At("HEAD")
    )
    private void skyblockenhancements$onTooltipHead(
            Font font,
            List<ClientTooltipComponent> components,
            int x,
            int y,
            ClientTooltipPositioner positioner,
            Identifier style,
            boolean hasFirstLineSpacing,
            CallbackInfo ci) {
        TooltipScroll.onTooltipHead(components, x, y);
    }

    @WrapOperation(
            method = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;positionTooltip(IIIIII)Lorg/joml/Vector2ic;"
            )
    )
    private Vector2ic skyblockenhancements$wrapPositioner(
            ClientTooltipPositioner positioner,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY,
            int tooltipWidth,
            int tooltipHeight,
            Operation<Vector2ic> original) {
        Vector2ic basePos = original.call(
                positioner, screenWidth, screenHeight, mouseX, mouseY, tooltipWidth, tooltipHeight);
        return TooltipScroll.adjustPositionAndUpdate(
                basePos, screenWidth, screenHeight, tooltipWidth, tooltipHeight);
    }

    @Inject(
            method = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/joml/Matrix3x2fStack;pushMatrix()Lorg/joml/Matrix3x2fStack;",
                    shift = At.Shift.AFTER
            )
    )
    private void skyblockenhancements$applyScrollOffset(
            Font font,
            List<ClientTooltipComponent> components,
            int x,
            int y,
            ClientTooltipPositioner positioner,
            Identifier style,
            boolean hasFirstLineSpacing,
            CallbackInfo ci) {
        if (!components.isEmpty()) {
            TooltipScroll.applyScrollOffset(pose);
        }
    }*/
    //?}
}
