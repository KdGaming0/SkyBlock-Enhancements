package com.github.kd_gaming1.skyblockenhancements.feature.resourcepack;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackCompatibility;

/**
 * Renders a subtle incompatibility tint, small corner {@code !} marker, and targeted hover tooltip
 * for version-mismatched resource packs instead of vanilla's bright red banner and confirmation
 * popup.
 */
public final class PackCompatibilityIndicator {

    /** Subtle ~20% translucent warm red/amber wash drawn behind the pack icon and text. */
    public static final int SUBTLE_TINT_COLOR = 0x33771800;

    private static final int ICON_COLOR = 0xFFFFAA00;
    private static final int ICON_HOVER_COLOR = 0xFFFFFF55;
    private static final int HITBOX_WIDTH = 14;
    private static final int HITBOX_HEIGHT = 12;

    private static final Component TOOLTIP_TITLE =
            Component.translatable("skyblock_enhancements.pack_compat.tooltip_title");

    private PackCompatibilityIndicator() {}

    public static void renderBadgeAndTooltip(
            GuiGraphicsExtractor graphics,
            Font font,
            PackCompatibility compatibility,
            int contentRight,
            int contentBottom,
            int mouseX,
            int mouseY,
            boolean isHovering) {
        boolean hoveringBadge =
                isHovering
                        && mouseX >= contentRight - HITBOX_WIDTH
                        && mouseX <= contentRight
                        && mouseY >= contentBottom - HITBOX_HEIGHT
                        && mouseY <= contentBottom;

        graphics.text(
                font,
                "!",
                contentRight - 6,
                contentBottom - 9,
                hoveringBadge ? ICON_HOVER_COLOR : ICON_COLOR,
                true);

        if (hoveringBadge) {
            graphics.setComponentTooltipForNextFrame(
                    font,
                    List.of(TOOLTIP_TITLE, compatibility.getDescription()),
                    mouseX,
                    mouseY);
        }
    }
}
