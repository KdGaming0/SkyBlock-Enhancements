package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** The color and formatting of one kind of text. {@code color} has no opacity. */
public record TextLook(int color, boolean bold, boolean italic, boolean underlined, boolean strikethrough) {

    public TextLook {
        color &= 0xFFFFFF;
    }

    public static TextLook of(int color) {
        return new TextLook(color, false, false, false, false);
    }

    public TextLook withColor(int color) {
        return new TextLook(color, bold, italic, underlined, strikethrough);
    }

    public TextLook withBold(boolean bold) {
        return new TextLook(color, bold, italic, underlined, strikethrough);
    }

    public TextLook withItalic(boolean italic) {
        return new TextLook(color, bold, italic, underlined, strikethrough);
    }

    public TextLook withUnderlined(boolean underlined) {
        return new TextLook(color, bold, italic, underlined, strikethrough);
    }

    public TextLook withStrikethrough(boolean strikethrough) {
        return new TextLook(color, bold, italic, underlined, strikethrough);
    }

    /** Builds the Minecraft {@link Style} setting all flags so nothing is inherited from parents. */
    public Style toStyle() {
        return Style.EMPTY
                .withColor(color)
                .withBold(bold)
                .withItalic(italic)
                .withUnderlined(underlined)
                .withStrikethrough(strikethrough);
    }

    /** Sets everything, so nothing is taken over from the text this is added to. */
    public MutableComponent apply(MutableComponent text) {
        return text.withStyle(toStyle());
    }

    public MutableComponent text(String text) {
        return apply(Component.literal(text));
    }
}
