package com.github.kd_gaming1.skyblockenhancements.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.function.Supplier;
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
    private static final int CHECKLIST_TEXT_X = 19;
    private static final int CHECK_BOX = 12;
    /** A list below a button at least this wide is as wide as the button, and cuts longer names. Not a checklist. */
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
            boolean muted,
            boolean checkBox,
            Runnable onSelect) {

        /** A choice between values, with a check mark if it is the current one. */
        public static Item option(Component text, boolean selected, Runnable onSelect) {
            return new Item(text, null, selected, true, false, false, false, false, onSelect);
        }

        public static Item action(Component text, Runnable onSelect) {
            return option(text, false, onSelect);
        }

        /** One of several that can be on at once, for {@link #openChecklist}. */
        public static Item check(Component text, boolean checked, Runnable onToggle) {
            return new Item(text, null, checked, true, false, false, false, true, onToggle);
        }

        public Item withHint(Component hint) {
            return new Item(text, hint, selected, enabled, separated, danger, muted, checkBox, onSelect);
        }

        public Item enabledIf(boolean enabled) {
            return new Item(text, hint, selected, enabled, separated, danger, muted, checkBox, onSelect);
        }

        /** Draws a divider above this item. */
        public Item withDivider() {
            return new Item(text, hint, selected, enabled, true, danger, muted, checkBox, onSelect);
        }

        public Item asDanger() {
            return new Item(text, hint, selected, enabled, separated, true, muted, checkBox, onSelect);
        }

        /** Looks disabled, but can still be clicked. */
        public Item asMuted() {
            return new Item(text, hint, selected, enabled, separated, danger, true, checkBox, onSelect);
        }
    }

    private final UiTheme theme;
    private List<Item> items = List.of();
    private boolean list;
    /** Gives the items again after one was chosen, for a menu that stays open. Otherwise null. */
    private Supplier<List<Item>> checklist;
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
        checklist = null;
    }

    /**
     * Opens as a dropdown that stays open, to choose several things. {@code choices} is asked again after
     * each click, and always has to give the same number of items.
     */
    public void openChecklist(
            Font font, AbstractWidget anchor, Supplier<List<Item>> choices, int screenW, int screenH) {
        list = true;
        checklist = choices;
        open(font, choices.get(), anchor.getX() + FRAME, anchor.getY(), anchor.getY() + anchor.getHeight(),
                anchor.getWidth() - 2 * FRAME, screenW, screenH);
        highlighted = 0;
        scroll = 0;
    }

    /** Opens as a dropdown below {@code anchor}, or above it when there is more room there. */
    public void open(Font font, AbstractWidget anchor, List<Item> choices, int screenW, int screenH) {
        list = true;
        checklist = null;
        open(font, choices, anchor.getX() + FRAME, anchor.getY(), anchor.getY() + anchor.getHeight(),
                anchor.getWidth() - 2 * FRAME, screenW, screenH);
    }

    /** Opens as a right-click menu at the mouse. */
    public void openAt(Font font, int mouseX, int mouseY, List<Item> choices, int screenW, int screenH) {
        list = false;
        checklist = null;
        open(font, choices, mouseX, mouseY, mouseY, 0, screenW, screenH);
    }

    private void open(
            Font font, List<Item> choices, int left, int top, int bottom, int minWidth, int screenW, int screenH) {
        items = List.copyOf(choices);
        rowH = list && checklist == null ? LIST_ROW_H : MENU_ROW_H;
        textX = checklist != null ? CHECKLIST_TEXT_X : list ? LIST_TEXT_X : MENU_TEXT_X;
        w = minWidth;
        boolean fixedWidth = list && checklist == null && minWidth >= MIN_LIST_W;
        int endSpace = 6 + (checklist != null ? SCROLLBAR_SPACE : 0);
        highlighted = 0;
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            int hintW = item.hint() != null ? HINT_GAP + font.width(item.hint()) : 0;
            if (!fixedWidth) {
                w = Math.max(w, textX + font.width(item.text()) + hintW + endSpace);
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
        if (item.checkBox()) {
            int boxY = rowY + (rowH - CHECK_BOX) / 2;
            UiDraw.sprite(graphics, theme.inset(), x + 3, boxY, CHECK_BOX, CHECK_BOX);
            if (item.selected()) {
                theme.drawIcon(graphics, theme.checkIcon, x + 1, boxY - 2, theme.colors().accent());
            }
        }
        int color = !item.enabled() || item.muted()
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
        UiWidget.playClickSound();
        if (checklist == null) {
            close();
            item.onSelect().run();
        } else {
            item.onSelect().run();
            items = List.copyOf(checklist.get());
        }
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
