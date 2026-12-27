package com.github.kd_gaming1.skyblockenhancements.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Drawing helpers shared by the {@code ui} widgets and the screens using them. */
public final class UiDraw {

    private static final String ELLIPSIS = "…";
    private static final int ICON_SHADOW = 0xFF2A2A2A;
    private static final int ARROW_W = 5;

    private UiDraw() {}

    public static void sprite(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y, int w, int h) {
        graphics.blitSprite(GuiPipeline.TEXTURED, sprite, x, y, w, h);
    }

    static void icon(GuiGraphicsExtractor graphics, Identifier icon, int x, int y, int color, boolean shadow) {
        int size = UiTheme.ICON_SIZE;
        if (shadow) {
            graphics.blitSprite(GuiPipeline.TEXTURED, icon, x + 1, y + 1, size, size, ICON_SHADOW);
        }
        graphics.blitSprite(GuiPipeline.TEXTURED, icon, x, y, size, size, color);
    }

    /** The small triangle of a dropdown, against the right end of a control. */
    public static void dropdownArrow(GuiGraphicsExtractor graphics, int right, int y, int h, int color) {
        int x = right - ARROW_W - 6;
        int top = y + (h - 3) / 2;
        for (int row = 0; row < 3; row++) {
            graphics.fill(x + row, top + row, x + ARROW_W - row, top + row + 1, color);
        }
    }

    /** The y at which one line of text is vertically centered in a control. */
    public static int textY(int y, int h) {
        return y + (h - 8) / 2;
    }

    /** For text over the world or on black. On a theme's surface, use {@link UiTheme#drawText}. */
    public static void text(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
        graphics.text(font, text, x, y, color, true);
    }

    public static void centeredText(
            GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int w, int h, int color) {
        int textW = font.width(text);
        if (textW <= w) {
            text(graphics, font, text, x + (w - textW + 1) / 2, textY(y, h), color);
            return;
        }
        Component fitted = truncateText(font, text, w);
        text(graphics, font, fitted, centeredX(font, fitted, x, w), textY(y, h), color);
    }

    static int centeredX(Font font, Component text, int x, int w) {
        return x + (w - font.width(text) + 1) / 2;
    }

    /** Cuts text that is too wide and ends it with an ellipsis. */
    public static Component fitText(Font font, Component text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        return truncateText(font, text, maxWidth);
    }

    static Component truncateText(Font font, Component text, int maxWidth) {
        int room = Math.max(0, maxWidth - font.width(ELLIPSIS));
        return Component.literal(font.plainSubstrByWidth(text.getString(), room) + ELLIPSIS)
                .withStyle(text.getStyle());
    }
}
