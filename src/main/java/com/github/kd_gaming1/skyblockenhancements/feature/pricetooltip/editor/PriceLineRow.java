package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiWidget;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** One line in the list of the editor, which can be opened or dragged to another place. */
final class PriceLineRow extends UiWidget {

    static final int HEIGHT = 14;

    private static final int NAME_X = 14;

    private final Component info;
    private final boolean faint;
    private final boolean dragged;
    private final DoubleConsumer onPress;
    private final Runnable onOpen;

    /**
     * {@code info} is shown on the right. {@code onPress} gets the y of a press with the mouse, which the screen
     * turns into a click or a drag, and {@code onOpen} is for the keyboard.
     */
    PriceLineRow(
            UiTheme theme, int x, int y, int w, Component name, Component info, boolean faint, boolean dragged,
            DoubleConsumer onPress, Runnable onOpen) {
        super(theme, x, y, w, HEIGHT, name);
        this.info = info;
        this.faint = faint;
        this.dragged = dragged;
        this.onPress = onPress;
        this.onOpen = onOpen;
    }

    @Override
    protected void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        UiTheme.Colors colors = theme.colors();
        int x = getX();
        int y = getY();
        int right = x + getWidth();
        boolean highlighted = isHovered() || isFocused() || dragged;
        if (highlighted) {
            graphics.fill(x, y, right, y + HEIGHT, colors.hoverFill());
        }
        int gripColor = highlighted ? colors.text() : colors.textFaint();
        graphics.fill(x + 4, y + 5, x + 10, y + 6, gripColor);
        graphics.fill(x + 4, y + 8, x + 10, y + 9, gripColor);
        int color = dragged
                ? colors.textSelected()
                : highlighted ? colors.textStrong() : faint ? colors.textFaint() : colors.text();
        int infoX = right - 3 - font.width(info);
        int textY = UiDraw.textY(y, HEIGHT);
        theme.drawText(graphics, font, UiDraw.fitText(font, getMessage(), infoX - x - NAME_X - 4), x + NAME_X, textY, color);
        theme.drawText(graphics, font, info, infoX, textY, colors.textMuted());
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        onPress.accept(event.y());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return pressWithKey(event, onOpen);
    }
}
