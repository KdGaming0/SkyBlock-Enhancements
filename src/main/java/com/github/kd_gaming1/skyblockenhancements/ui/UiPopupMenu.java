package com.github.kd_gaming1.skyblockenhancements.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Dropdown list or right-click menu. The current entry of a list is gold, also while hovered. The
 * screen draws it last and, while it is open, sends it all input instead of its widgets.
 */
public final class UiPopupMenu {

    private static final int MENU_ROW_H = 14;
    private static final int LIST_ROW_H = 16;
    /** Leaves room for a check mark. */
    private static final int MENU_TEXT_X = 14;
    private static final int LIST_TEXT_X = 6;
    /** A list below a button at least this wide is as wide as the button, and cuts longer names. */
    private static final int MIN_LIST_W = 60;
    private static final int SCROLLBAR_SPACE = 4;
    private static final int HINT_GAP = 12;
    private static final int FRAME = 3;
    private static final int SCREEN_MARGIN = FRAME + 1;
    private static final Component CHECK = Component.literal("✔");

    /** One choice. {@code hint} is shown on the right, such as a shortcut, and may be null. */
    public record Item(
            Component text,
            Component hint,
            boolean selected,
            boolean enabled,
            boolean separated,
            boolean danger,
            Runnable onSelect) {

        /** A choice between values, with a check mark if it is the current one. */
        public static Item option(Component text, boolean selected, Runnable onSelect) {
            return new Item(text, null, selected, true, false, false, onSelect);
        }

        public static Item action(Component text, Runnable onSelect) {
            return option(text, false, onSelect);
        }

        public Item withHint(Component hint) {
            return new Item(text, hint, selected, enabled, separated, danger, onSelect);
        }

        public Item enabledIf(boolean enabled) {
            return new Item(text, hint, selected, enabled, separated, danger, onSelect);
        }

        /** Draws a divider above this item. */
        public Item withDivider() {
            return new Item(text, hint, selected, enabled, true, danger, onSelect);
        }

        public Item asDanger() {
            return new Item(text, hint, selected, enabled, separated, true, onSelect);
        }
    }

    private final UiTheme theme;
    private List<Item> items = List.of();
    private boolean list;
    private int rowH;
    private int textX;
    private int x;
    private int y;
    private int w;
    private int visibleRows;
    private int scroll;
    private int highlighted;
    private int lastMouseX;
    private int lastMouseY;

    public UiPopupMenu(UiTheme theme) {
        this.theme = theme;
    }

    public boolean isOpen() {
        return !items.isEmpty();
    }

    public void close() {
        items = List.of();
    }

    /** Opens as a dropdown below {@code anchor}, or above it when there is more room there. */
    public void open(Font font, AbstractWidget anchor, List<Item> choices, int screenW, int screenH) {
        list = true;
        open(font, choices, anchor.getX() + FRAME, anchor.getY(), anchor.getY() + anchor.getHeight(),
                anchor.getWidth() - 2 * FRAME, screenW, screenH);
    }

    /** Opens as a right-click menu at the mouse. */
    public void openAt(Font font, int mouseX, int mouseY, List<Item> choices, int screenW, int screenH) {
        list = false;
        open(font, choices, mouseX, mouseY, mouseY, 0, screenW, screenH);
    }

    private void open(
            Font font, List<Item> choices, int left, int top, int bottom, int minWidth, int screenW, int screenH) {
        items = List.copyOf(choices);
        rowH = list ? LIST_ROW_H : MENU_ROW_H;
        textX = list ? LIST_TEXT_X : MENU_TEXT_X;
        w = minWidth;
        boolean fixedWidth = list && minWidth >= MIN_LIST_W;
        highlighted = 0;
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            int hintW = item.hint() != null ? HINT_GAP + font.width(item.hint()) : 0;
            if (!fixedWidth) {
                w = Math.max(w, textX + font.width(item.text()) + hintW + 6);
            }
            if (item.selected()) {
                highlighted = i;
            }
        }
        x = Math.max(SCREEN_MARGIN, Math.min(left, screenW - w - SCREEN_MARGIN));

        int roomBelow = screenH - bottom - SCREEN_MARGIN - FRAME;
        int roomAbove = top - SCREEN_MARGIN - FRAME;
        boolean below = roomBelow >= items.size() * rowH || roomBelow >= roomAbove;
        visibleRows = Math.clamp((below ? roomBelow : roomAbove) / rowH, 1, Math.max(1, items.size()));
        y = below ? bottom + FRAME : top - FRAME - visibleRows * rowH;

        scroll = 0;
        scrollToHighlighted();
        lastMouseX = Integer.MIN_VALUE;
        lastMouseY = Integer.MIN_VALUE;
    }

    public void render(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
        // Only a moving mouse takes the highlight, so it does not fight the arrow keys.
        if (mouseX != lastMouseX || mouseY != lastMouseY) {
            lastMouseX = mouseX;
            lastMouseY = mouseY;
            int hovered = itemAt(mouseX, mouseY);
            if (hovered >= 0) {
                highlighted = hovered;
            }
        }

        graphics.nextStratum();
        int h = visibleRows * rowH;
        UiDraw.sprite(graphics, theme.popupCard(), x - FRAME, y - FRAME, w + 2 * FRAME, h + 2 * FRAME);
        for (int row = 0; row < visibleRows; row++) {
            int index = scroll + row;
            renderItem(graphics, font, items.get(index), y + row * rowH, index == highlighted);
        }

        if (visibleRows < items.size()) {
            int thumbH = Math.max(8, h * visibleRows / items.size());
            int thumbY = y + (h - thumbH) * scroll / (items.size() - visibleRows);
            graphics.fill(x + w - 3, thumbY, x + w - 1, thumbY + thumbH, theme.colors().text());
        }
    }

    private void renderItem(GuiGraphicsExtractor graphics, Font font, Item item, int rowY, boolean isHighlighted) {
        boolean active = isHighlighted && item.enabled();
        if (active) {
            graphics.fill(x, rowY, x + w, rowY + rowH, theme.colors().hoverFill());
        }
        if (item.separated()) {
            graphics.fill(x, rowY, x + w, rowY + 1, theme.colors().line());
        }
        int textY = UiDraw.textY(rowY, rowH);
        if (!list && item.selected()) {
            theme.drawText(graphics, font, CHECK, x + 4, textY, theme.colors().textSelected());
        }
        int color = !item.enabled()
                ? theme.colors().textFaint()
                : item.danger()
                        ? theme.colors().danger()
                        : item.selected() ? theme.colors().textSelected() : active ? theme.colors().textStrong() : theme.colors().text();
        int right = x + w - 6 - (visibleRows < items.size() ? SCROLLBAR_SPACE : 0);
        if (item.hint() != null) {
            int hintX = right - font.width(item.hint());
            theme.drawText(graphics, font, item.hint(), hintX, textY, theme.colors().textFaint());
            right = hintX - 4;
        }
        theme.drawText(graphics, font, UiDraw.fitText(font, item.text(), right - x - textX), x + textX, textY, color);
    }

    public void mouseClicked(MouseButtonEvent event) {
        int index = itemAt(event.x(), event.y());
        if (index < 0) {
            close();
        } else if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            choose(index);
        }
    }

    public void mouseScrolled(double amount) {
        scroll = Math.clamp(scroll - (int) Math.signum(amount), 0, items.size() - visibleRows);
        lastMouseX = Integer.MIN_VALUE; // A different item is under the mouse now.
    }

    public void keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            close();
        } else if (event.isUp() || event.isDown()) {
            highlighted = Math.floorMod(highlighted + (event.isUp() ? -1 : 1), items.size());
            scrollToHighlighted();
        } else if (event.isConfirmation()) {
            choose(highlighted);
        }
    }

    private void choose(int index) {
        Item item = items.get(index);
        if (!item.enabled()) {
            return;
        }
        close();
        UiWidget.playClickSound();
        item.onSelect().run();
    }

    private int itemAt(double mouseX, double mouseY) {
        if (mouseX < x || mouseX >= x + w || mouseY < y || mouseY >= y + visibleRows * rowH) {
            return -1;
        }
        return scroll + (int) ((mouseY - y) / rowH);
    }

    private void scrollToHighlighted() {
        scroll = Math.clamp(scroll, Math.max(0, highlighted - visibleRows + 1), highlighted);
    }
}
