package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiGraphic;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiWidget;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A row with a preview of every button style. */
final class StyleSwatchPicker extends UiWidget {

    static final int HEIGHT = UiTheme.SLOT_SIZE;

    private static final int GAP = 3;
    private static final int STEP = HEIGHT + GAP;
    private static final ButtonStyle[] STYLES = ButtonStyle.values();

    private final ButtonStyle selected;
    private final int color;
    private final UiGraphic icon;
    private final Consumer<ButtonStyle> onPick;
    private int tooltipIndex = -1;

    StyleSwatchPicker(
            UiTheme theme,
            int x,
            int y,
            Component name,
            ButtonStyle selected,
            int color,
            UiGraphic icon,
            Consumer<ButtonStyle> onPick) {
        super(theme, x, y, STYLES.length * STEP - GAP, HEIGHT, name);
        this.selected = selected;
        this.color = color;
        this.icon = icon;
        this.onPick = onPick;
    }

    @Override
    protected void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int hovered = isHovered() ? indexAt(mouseX) : -1;
        if (hovered != tooltipIndex) {
            tooltipIndex = hovered;
            setTooltip(hovered >= 0 ? Tooltip.create(ButtonInspector.enumLabel("style", STYLES[hovered])) : null);
        }

        for (int i = 0; i < STYLES.length; i++) {
            int x = getX() + i * STEP;
            int y = getY();
            if (STYLES[i] == ButtonStyle.TRANSPARENT && i != hovered) {
                UiDraw.sprite(graphics, theme.placeholder(), x, y, HEIGHT, HEIGHT);
            }
            ButtonRenderer.drawBackground(graphics, STYLES[i], color, x, y, HEIGHT, HEIGHT, i == hovered, false);
            if (icon != null) {
                icon.draw(graphics, x + 1, y + 1);
            }
            if (STYLES[i] == selected) {
                UiDraw.sprite(graphics, theme.selection, x - 1, y - 1, HEIGHT + 2, HEIGHT + 2);
            }
        }
        if (isFocused()) {
            UiDraw.sprite(graphics, theme.selection, getX() - 2, getY() - 2, getWidth() + 4, HEIGHT + 4);
        }
    }

    /** The swatch at this position, or -1 in a gap. */
    private int indexAt(double mouseX) {
        int offset = (int) mouseX - getX();
        return offset % STEP < HEIGHT ? Math.clamp(offset / STEP, 0, STYLES.length - 1) : -1;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        int index = indexAt(event.x());
        if (index >= 0) {
            onPick.accept(STYLES[index]);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!isActive() || !(event.isLeft() || event.isRight())) {
            return false;
        }
        int next = selected.ordinal() + (event.isLeft() ? -1 : 1);
        onPick.accept(STYLES[Math.floorMod(next, STYLES.length)]);
        return true;
    }
}
