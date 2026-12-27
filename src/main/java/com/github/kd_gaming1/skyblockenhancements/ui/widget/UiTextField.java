package com.github.kd_gaming1.skyblockenhancements.ui.widget;

import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Text box that looks like the vanilla one, with a white border while focused. Unlike that one, its
 * placeholder stays until something is typed, and it can have a button that clears it.
 */
public final class UiTextField extends EditBox {

    private static final WidgetSprites BOX = new WidgetSprites(
            Identifier.withDefaultNamespace("widget/text_field"),
            Identifier.withDefaultNamespace("widget/text_field_highlighted"));

    private static final int TEXT_COLOR = 0xFFE0E0E0;

    /** Vanilla starts the text this far in. */
    private static final int TEXT_INSET = 4;

    private static final int CLEAR_W = 12;
    private static final Component CLEAR = Component.literal("×");

    private final Font font;
    private Component placeholder;
    private Component fittedPlaceholder;
    private int fittedPlaceholderWidth = -1;
    private final boolean clearable;

    public UiTextField(
            int x, int y, int w, int h, Component name, Component placeholder, boolean clearable) {
        super(Minecraft.getInstance().font, x, y, w, h, name);
        this.font = Minecraft.getInstance().font;
        this.placeholder = placeholder;
        this.clearable = clearable;
        setTextColor(TEXT_COLOR);
        setTextColorUneditable(UiTheme.ON_DARK.textFaint());
        setTooltipDelay(UiWidget.TOOLTIP_DELAY);
    }

    public void setPlaceholder(Component placeholder) {
        this.placeholder = placeholder;
        this.fittedPlaceholder = null;
        this.fittedPlaceholderWidth = -1;
    }

    /** The field is not public in every Minecraft version. */
    public void setShown(boolean shown) {
        visible = shown;
    }

    /** Turns the text red, for something that cannot be used. */
    public void setInvalid(boolean invalid) {
        setTextColor(invalid ? UiTheme.ON_DARK.danger() : TEXT_COLOR);
    }

    /** Stops vanilla from drawing the box over the placeholder. The text keeps its inset, which uses the field instead. */
    @Override
    public boolean isBordered() {
        return false;
    }

    @Override
    public int getInnerWidth() {
        return getWidth() - 2 * TEXT_INSET - (clearable ? CLEAR_W : 0);
    }

    //? if >=26.4 {
    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        renderBox(graphics, graphics.mouseX());
        super.extractWidgetRenderState(graphics);
    }
    //?} else {
    /*@Override
    public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        renderBox(graphics, mouseX);
        super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
    }
    *///?}

    private void renderBox(GuiGraphicsExtractor graphics, int mouseX) {
        UiDraw.sprite(graphics, BOX.get(isActive(), isFocused()), getX(), getY(), getWidth(), getHeight());
        int textY = UiDraw.textY(getY(), getHeight());
        if (getValue().isEmpty()) {
            int innerW = getInnerWidth();
            if (fittedPlaceholder == null || fittedPlaceholderWidth != innerW) {
                fittedPlaceholder = UiDraw.fitText(font, placeholder, innerW);
                fittedPlaceholderWidth = innerW;
            }
            UiDraw.text(
                    graphics,
                    font,
                    fittedPlaceholder,
                    getX() + TEXT_INSET,
                    textY,
                    UiTheme.ON_DARK.textFaint());
        } else if (clearable) {
            boolean hovered = isHovered() && isOverClear(mouseX);
            UiDraw.text(
                    graphics,
                    font,
                    CLEAR,
                    getX() + getWidth() - CLEAR_W + 2,
                    textY,
                    hovered ? UiTheme.ON_DARK.textStrong() : UiTheme.ON_DARK.textMuted());
        }
    }

    private boolean isOverClear(double mouseX) {
        return clearable && mouseX >= getX() + getWidth() - CLEAR_W;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (isOverClear(event.x()) && !getValue().isEmpty()) {
            setValue("");
            UiWidget.playClickSound();
        } else {
            super.onClick(event, doubleClick);
        }
    }
}
