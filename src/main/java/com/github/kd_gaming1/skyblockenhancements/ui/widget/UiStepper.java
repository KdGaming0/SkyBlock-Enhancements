package com.github.kd_gaming1.skyblockenhancements.ui.widget;

import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** {@code [ - | value | + ]} for a number with a small range. */
public final class UiStepper extends UiWidget {

    private static final int STEP_BUTTON_W = 15;
    private static final Component MINUS = Component.literal("-");
    private static final Component PLUS = Component.literal("+");

    private final int min;
    private final int max;
    private final int step;
    private final IntConsumer onChange;
    private int value;
    private Component valueText;

    public UiStepper(
            UiTheme theme,
            int x,
            int y,
            int w,
            int h,
            Component name,
            int value,
            int min,
            int max,
            int step,
            IntConsumer onChange) {
        super(theme, x, y, w, h, name);
        this.value = value;
        this.valueText = Component.literal(String.valueOf(value));
        this.min = min;
        this.max = max;
        this.step = step;
        this.onChange = onChange;
    }

    @Override
    protected void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        UiDraw.sprite(graphics, theme.inset(), x, y, w, h);
        renderStepButton(graphics, MINUS, x, mouseX, -1);
        renderStepButton(graphics, PLUS, x + w - STEP_BUTTON_W, mouseX, 1);
        theme.drawCenteredText(
                graphics,
                font,
                valueText,
                x + STEP_BUTTON_W,
                y,
                w - 2 * STEP_BUTTON_W,
                h,
                active ? theme.colors().textStrong() : theme.colors().textFaint());
        if (isFocused()) {
            UiDraw.sprite(graphics, theme.selection, x, y, w, h);
        }
    }

    private void renderStepButton(GuiGraphicsExtractor graphics, Component symbol, int x, int mouseX, int direction) {
        boolean enabled = active && canStep(direction);
        boolean hovered = enabled && isHovered() && directionAt(mouseX) == direction;
        UiDraw.sprite(graphics, theme.card(), x, getY(), STEP_BUTTON_W, getHeight());
        if (hovered) {
            UiDraw.sprite(graphics, theme.cardHover(), x, getY(), STEP_BUTTON_W, getHeight());
        }
        int color = !enabled ? theme.colors().textFaint() : hovered ? theme.colors().textStrong() : theme.colors().text();
        theme.drawCenteredText(
                graphics, font, symbol, x, getY(), STEP_BUTTON_W, getHeight(), color);
    }

    /** -1 over the minus button, 1 over the plus button, and 0 over the value. */
    private int directionAt(double mouseX) {
        if (mouseX < getX() + STEP_BUTTON_W) {
            return -1;
        }
        return mouseX >= getX() + getWidth() - STEP_BUTTON_W ? 1 : 0;
    }

    private boolean canStep(int direction) {
        return direction < 0 ? value > min : value < max;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        step(directionAt(event.x()));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!isActive() || !(event.isLeft() || event.isRight())) {
            return false;
        }
        step(event.isLeft() ? -1 : 1);
        return true;
    }

    private void step(int direction) {
        if (direction != 0 && canStep(direction)) {
            value = Math.clamp(value + direction * step, min, max);
            valueText = Component.literal(String.valueOf(value));
            onChange.accept(value);
        }
    }
}
