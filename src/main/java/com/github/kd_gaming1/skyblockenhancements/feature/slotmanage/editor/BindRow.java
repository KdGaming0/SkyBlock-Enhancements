package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.editor;

import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.widget.UiRowContent;
import com.github.kdgaming0.enhancedui.widget.UiWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/** A bind in the list, with a button to remove it while the mouse is over it. */
final class BindRow extends UiWidget {

    private static final int REMOVE_W = UiTheme.ICON_SIZE;

    /** The inventory slot of the bind. */
    final int source;
    private final UiRowContent content;
    private final Runnable onRemove;

    BindRow(UiTheme theme, int x, int y, int w, int source, UiRowContent content, Runnable onRemove) {
        super(theme, x, y, w, content.height(), content.name());
        this.source = source;
        this.content = content;
        this.onRemove = onRemove;
        setSilent(); // Removing a bind has its own sound.
    }

    boolean isMarked() {
        return isHovered() || isFocused();
    }

    @Override
    protected void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        boolean marked = isMarked();
        int x = getX();
        int y = getY();
        int contentW = marked ? getWidth() - REMOVE_W : getWidth();
        content.render(graphics, theme, font, x, y, contentW, getHeight(), marked, false);
        if (marked) {
            boolean onButton = isHovered() && mouseX >= x + contentW;
            graphics.fill(x + contentW, y, x + getWidth(), y + getHeight(), theme.colors().hoverFill());
            theme.drawIcon(graphics, theme.icon("trash"), x + contentW, y + (getHeight() - UiTheme.ICON_SIZE) / 2,
                    onButton ? theme.colors().dangerHovered() : theme.colors().danger());
        }
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (event.x() >= getX() + getWidth() - REMOVE_W) {
            onRemove.run();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return pressWithKey(event, onRemove);
    }
}
