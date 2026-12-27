package com.github.kd_gaming1.skyblockenhancements.ui;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Look of every menu: Minecraft-style raised and pressed surfaces in neutral greys, with gold for
 * whatever is selected. The textures are in {@code textures/gui/sprites/ui} of the mod that uses this
 * package. Ask for colors and textures while drawing, because the user can switch modes at any time.
 */
public final class UiTheme {

    /**
     * Colors for text and lines on this theme's surfaces.
     *
     * @param text titles, labels and button text
     * @param textStrong hovered text and values
     * @param textMuted extra information and hints
     * @param textFaint anything unavailable or not in use
     * @param textSelected whatever is selected, and the main action
     * @param accent the same as lines and outlines, which can be brighter than text
     * @param line separates parts of a card
     * @param hoverFill drawn over a hovered row
     * @param cover fades out an unavailable item
     */
    public record Colors(
            int text,
            int textStrong,
            int textMuted,
            int textFaint,
            int textSelected,
            int accent,
            int danger,
            int line,
            int hoverFill,
            int cover,
            boolean textShadow) {}

    /** For everything on a dark background in every mode, such as text fields and text over the world. */
    public static final Colors ON_DARK = new Colors(
            0xFFAAAAAA,
            0xFFFFFFFF,
            0xFF808080,
            0xFF6A6A6A,
            0xFFF5C842,
            0xFFF5C842,
            0xFFFF5555,
            0xFF434343,
            0x18FFFFFF,
            0xB01C1C1C,
            true);

    private static final Colors ON_LIGHT = new Colors(
            0xFF404040,
            0xFF000000,
            0xFF555555,
            0xFF777777,
            0xFF7A5200,
            0xFFC8930A,
            0xFFAA0000,
            0xFF8B8B8B,
            0x18000000,
            0xB0C6C6C6,
            false);

    /** Darkens the world behind a menu. */
    public static final int SCRIM = 0xA0000000;
    public static final int SLOT_HOVER_FILL = 0x40FFFFFF;

    // ── Sizes ──────────────────────────────────────────────────────────────────

    public static final int GAP = 3;
    public static final int CONTROL_H = 16;
    public static final int LARGE_CONTROL_H = 20;
    public static final int SLOT_SIZE = 18;
    public static final int ICON_SIZE = 16;

    // ── Sprites ────────────────────────────────────────────────────────────────

    /** Gold outline drawn around a selected or focused element. */
    public final Identifier selection;
    /** Drawn around something selected, hovered or still empty in a preview over the world. */
    public final Identifier outlineSelected;
    public final Identifier outlineHover;
    public final Identifier outlineEmpty;
    public final Identifier checkIcon;

    private final Sprites dark;
    private final Sprites light;
    private final Sprites transparent;

    /** The textures every mode has its own version of. */
    private record Sprites(
            Identifier panel,
            Identifier card,
            Identifier cardHover,
            Identifier cardSelected,
            Identifier inset,
            Identifier slot,
            Identifier placeholder) {}

    private final String namespace;
    private final Supplier<UiThemeMode> mode;

    /**
     * {@code namespace} is the id of the mod whose assets contain the textures. {@code mode} usually
     * reads a setting.
     */
    public UiTheme(String namespace, Supplier<UiThemeMode> mode) {
        this.namespace = namespace;
        this.mode = mode;
        this.dark = sprites("dark/");
        this.light = sprites("light/");
        this.transparent = sprites("transparent/");
        this.selection = sprite("selection");
        this.outlineSelected = sprite("outline_selected");
        this.outlineHover = sprite("outline_hover");
        this.outlineEmpty = sprite("outline_empty");
        this.checkIcon = icon("check");
    }

    private Sprites sprites(String folder) {
        return new Sprites(
                sprite(folder + "panel"),
                sprite(folder + "card"),
                sprite(folder + "card_hover"),
                sprite(folder + "card_selected"),
                sprite(folder + "inset"),
                sprite(folder + "slot"),
                sprite(folder + "placeholder"));
    }

    private Identifier sprite(String path) {
        return Identifier.fromNamespaceAndPath(namespace, "ui/" + path);
    }

    public UiThemeMode mode() {
        return mode.get();
    }

    private Sprites sprites() {
        return switch (mode()) {
            case DARK -> dark;
            case LIGHT -> light;
            case TRANSPARENT -> transparent;
        };
    }

    public Colors colors() {
        return mode() == UiThemeMode.LIGHT ? ON_LIGHT : ON_DARK;
    }

    /** Frame of a dialog. */
    public Identifier panel() {
        return sprites().panel();
    }

    /** Raised surface, for groups of controls and for buttons. */
    public Identifier card() {
        return sprites().card();
    }

    /** A {@link #card} for something that opens on top of other controls, so it is never see-through. */
    public Identifier popupCard() {
        return mode() == UiThemeMode.TRANSPARENT ? dark.card() : card();
    }

    /** Lighter edge drawn over a hovered {@link #card}. */
    public Identifier cardHover() {
        return sprites().cardHover();
    }

    /** Gold-edged card, for the main action. */
    public Identifier cardSelected() {
        return sprites().cardSelected();
    }

    /** Pressed-in surface, for switched-on buttons. */
    public Identifier inset() {
        return sprites().inset();
    }

    /** Item slot; repeats when drawn larger. */
    public Identifier slot() {
        return sprites().slot();
    }

    /** Dashed outline of something that is not there yet. */
    public Identifier placeholder() {
        return sprites().placeholder();
    }

    /** An icon of {@link #ICON_SIZE}, to use with {@code UiButton.withIcon}. */
    public Identifier icon(String name) {
        return sprite("icon/" + name);
    }

    /** A picture of the current mode, for a button that switches it. */
    public Identifier modeIcon() {
        return icon("theme_" + mode().name().toLowerCase(Locale.ROOT));
    }

    // ── Drawing on this theme's surfaces ───────────────────────────────────────

    /** Dark text on a light surface has no shadow, like vanilla's menu titles. */
    public void drawText(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
        graphics.text(font, text, x, y, color, colors().textShadow());
    }

    public void drawCenteredText(
            GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int w, int h, int color) {
        int textW = font.width(text);
        if (textW <= w) {
            drawText(graphics, font, text, x + (w - textW + 1) / 2, UiDraw.textY(y, h), color);
            return;
        }
        Component fitted = UiDraw.truncateText(font, text, w);
        drawText(graphics, font, fitted, UiDraw.centeredX(font, fitted, x, w), UiDraw.textY(y, h), color);
    }

    /** Draws a one-color icon with the same shadow as text. */
    public void drawIcon(GuiGraphicsExtractor graphics, Identifier icon, int x, int y, int color) {
        UiDraw.icon(graphics, icon, x, y, color, colors().textShadow());
    }
}
