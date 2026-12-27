package com.github.kd_gaming1.skyblockenhancements.ui.widget;

import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiGraphic;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A clickable list entry: an item or image in a slot, a name, and extra information on the right. */
public final class UiListRow extends UiWidget {

    private final UiGraphic item;
    private final Component info;
    private final Runnable onPress;

    public UiListRow(
            UiTheme theme, int x, int y, int w, UiGraphic item, Component name, Component info, Runnable onPress) {
        super(theme, x, y, w, UiTheme.SLOT_SIZE, name);
        this.item = item;
        this.info = info;
        this.onPress = onPress;
    }

    @Override
    protected void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = getX();
        int y = getY();
        int h = getHeight();
        int right = x + getWidth();
        boolean highlighted = isHovered() || isFocused();
        if (highlighted) {
            graphics.fill(x, y, right, y + h, theme.colors().hoverFill());
        }
        UiDraw.sprite(graphics, theme.slot(), x, y, h, h);
        item.draw(graphics, x + 1, y + 1);

        int textY = UiDraw.textY(y, h);
        int textX = x + h + 5;
        int infoX = right - 2 - font.width(info);
        theme.drawText(graphics, font, info, infoX, textY, theme.colors().textMuted());
        Component name = UiDraw.fitText(font, getMessage(), infoX - textX - 4);
        theme.drawText(graphics, font, name, textX, textY, highlighted ? theme.colors().textStrong() : theme.colors().text());
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        onPress.run();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return pressWithKey(event, onPress);
    }
}
