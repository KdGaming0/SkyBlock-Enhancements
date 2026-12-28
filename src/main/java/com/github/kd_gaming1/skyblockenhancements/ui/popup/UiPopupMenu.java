package com.github.kd_gaming1.skyblockenhancements.ui.popup;

import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiWidget;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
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
    /** A list below a button at least this wide is as wide as the button, and cuts longer names. */
    private static final int MIN_LIST_W = 60;
    private static final int SCROLLBAR_SPACE = 4;
    private static final int HINT_GAP = 12;
    private static final int FRAME = 3;
    private static final int SCREEN_MARGIN = FRAME + 1;
    private static final Component SUBMENU = Component.literal(">");
    private static final Component CHECK = Component.literal("✔");

    /**
     * One choice. {@code hint} is shown on the right, such as a shortcut, and may be null. So may
     * {@code submenu}, which opens beside the menu instead of {@code onSelect}.
     */
    public record Item(
            Component text,
            Component hint,
            boolean selected,
            boolean enabled,
            boolean separated,
            boolean danger,
            boolean muted,
            boolean checkBox,
            List<Item> submenu,
            Runnable onSelect) {

        /** A choice between values, with a check mark if it is the current one. */
        public static Item option(Component text, boolean selected, Runnable onSelect) {
            return new Item(text, null, selected, true, false, false, false, false, null, onSelect);
        }

        public static Item action(Component text, Runnable onSelect) {
            return option(text, false, onSelect);
        }

        /** Opens more choices beside the menu, which can have submenus too. */
        public static Item submenu(Component text, List<Item> choices) {
            return new Item(text, null, false, true, false, false, false, false, List.copyOf(choices), () -> {});
        }

        /** One of several that can be on at once, for {@link #openChecklist}. */
        public static Item check(Component text, boolean checked, Runnable onToggle) {
            return new Item(text, null, checked, true, false, false, false, true, null, onToggle);
        }

        public Item withHint(Component hint) {
            return new Item(text, hint, selected, enabled, separated, danger, muted, checkBox, submenu, onSelect);
        }

        public Item enabledIf(boolean enabled) {
            return new Item(text, hint, selected, enabled, separated, danger, muted, checkBox, submenu, onSelect);
        }

        /** Draws a divider above this item. */
        public Item withDivider() {
            return new Item(text, hint, selected, enabled, true, danger, muted, checkBox, submenu, onSelect);
        }

        public Item asDanger() {
            return new Item(text, hint, selected, enabled, separated, true, muted, checkBox, submenu, onSelect);
        }

        /** Looks disabled, but can still be clicked. */
        public Item asMuted() {
            return new Item(text, hint, selected, enabled, separated, danger, true, checkBox, submenu, onSelect);
        }
    }

    private final UiTheme theme;
    /** The menu this one is a submenu of, or null. */
    private final UiPopupMenu parent;
    /** The open submenu, or null, and the item it belongs to. */
    private UiPopupMenu child;
    private int childIndex;
    private Font font;
    private int screenW;
    private int screenH;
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
        this(theme, null);
    }

    private UiPopupMenu(UiTheme theme, UiPopupMenu parent) {
        this.theme = theme;
        this.parent = parent;
    }

    public boolean isOpen() {
        return !items.isEmpty();
    }

    public void close() {
        items = List.of();
        checklist = null;
        child = null;
    }

    private void closeAll() {
        if (parent != null) {
            parent.closeAll();
        }
        close();
    }

    // ── Submenus ───────────────────────────────────────────────────────────────

    private void openSubmenu(int index) {
        childIndex = index;
        child = new UiPopupMenu(theme, this);
        child.openBeside(this, items.get(index).submenu(), y + (index - scroll) * rowH);
    }

    /** To the right of {@code menu}, or to the left if there is no room, with the first item at {@code top}. */
    private void openBeside(UiPopupMenu menu, List<Item> choices, int top) {
        list = true;
        open(menu.font, choices, 0, top, top, 0, true, menu.screenW, menu.screenH);
        int right = menu.x + menu.w + 2 * FRAME;
        int left = menu.x - 2 * FRAME - w;
        boolean fitsRight = right + w + SCREEN_MARGIN <= screenW;
        boolean moreRoomRight = screenW - right >= menu.x;
        x = fitsRight || (left < SCREEN_MARGIN && moreRoomRight)
                ? Math.max(SCREEN_MARGIN, Math.min(right, screenW - w - SCREEN_MARGIN))
                : Math.max(SCREEN_MARGIN, left);
        visibleRows = Math.clamp((screenH - 2 * SCREEN_MARGIN) / rowH, 1, items.size());
        y = Math.max(SCREEN_MARGIN, Math.min(top, screenH - SCREEN_MARGIN - visibleRows * rowH));
        scroll = 0;
        scrollToHighlighted();
    }

    /** Closes the last submenu. Returns what opens it again, or null if there is none. */
    public Runnable closeSubmenu() {
        if (child == null) {
            return null;
        }
        List<Integer> path = new ArrayList<>();
        UiPopupMenu menu = this;
        while (true) {
            path.add(menu.childIndex);
            if (menu.child.child == null) {
                break;
            }
            menu = menu.child;
        }
        menu.child = null;
        return () -> openPath(path);
    }

    private void openPath(List<Integer> path) {
        UiPopupMenu menu = this;
        for (int index : path) {
            if (index >= menu.items.size() || menu.items.get(index).submenu() == null) {
                return;
            }
            menu.highlighted = index;
            menu.openSubmenu(index);
            menu = menu.child;
        }
    }

    // ── Opening ────────────────────────────────────────────────────────────────

    /**
     * Opens as a dropdown that stays open, to choose several things. {@code choices} is asked again after
     * each click, and always has to give the same number of items.
     */
    public void openChecklist(
            Font font, AbstractWidget anchor, Supplier<List<Item>> choices, int screenW, int screenH) {
        list = true;
        checklist = choices;
        open(font, choices.get(), anchor.getX() + FRAME, anchor.getY(), anchor.getY() + anchor.getHeight(),
                anchor.getWidth() - 2 * FRAME, true, screenW, screenH);
        highlighted = 0;
        scroll = 0;
    }

    /** Opens as a dropdown below {@code anchor}, or above it when there is more room there. */
    public void open(Font font, AbstractWidget anchor, List<Item> choices, int screenW, int screenH) {
        boolean hasHints = choices.stream().anyMatch(item -> item.hint() != null);
        openList(font, anchor, choices, hasHints || anchor.getWidth() - 2 * FRAME < MIN_LIST_W, screenW, screenH);
    }

    /** Like {@link #open}, for actions instead of values: it gets wider than the button if a name needs that. */
    public void openActions(Font font, AbstractWidget anchor, List<Item> choices, int screenW, int screenH) {
        openList(font, anchor, choices, true, screenW, screenH);
    }

    private void openList(
            Font font, AbstractWidget anchor, List<Item> choices, boolean fitNames, int screenW, int screenH) {
        list = true;
        checklist = null;
        open(font, choices, anchor.getX() + FRAME, anchor.getY(), anchor.getY() + anchor.getHeight(),
                anchor.getWidth() - 2 * FRAME, fitNames, screenW, screenH);
    }

    /** Opens as a right-click menu at the mouse. */
    public void openAt(Font font, int mouseX, int mouseY, List<Item> choices, int screenW, int screenH) {
        list = false;
        checklist = null;
        open(font, choices, mouseX, mouseY, mouseY, 0, true, screenW, screenH);
    }

    private void open(
            Font font,
            List<Item> choices,
            int left,
            int top,
            int bottom,
            int minWidth,
            boolean fitNames,
            int screenW,
            int screenH) {
        this.font = font;
        this.screenW = screenW;
        this.screenH = screenH;
        child = null;
        items = List.copyOf(choices);
        rowH = list && checklist == null ? LIST_ROW_H : MENU_ROW_H;
        textX = checklist != null ? CHECKLIST_TEXT_X : list ? LIST_TEXT_X : MENU_TEXT_X;
        w = minWidth;
        int endSpace = 6 + (checklist != null ? SCROLLBAR_SPACE : 0);
        highlighted = 0;
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            int hintW = item.hint() != null ? HINT_GAP + font.width(item.hint()) : 0;
            hintW += item.submenu() != null ? HINT_GAP + font.width(SUBMENU) : 0;
            if (fitNames) {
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
            int hovered = child != null && child.contains(mouseX, mouseY) ? -1 : itemAt(mouseX, mouseY);
            if (hovered >= 0) {
                highlighted = hovered;
            }
        }

        graphics.nextStratum();
        int h = visibleRows * rowH;
        UiDraw.sprite(graphics, theme.popupCard(), x - FRAME, y - FRAME, w + 2 * FRAME, h + 2 * FRAME);
        for (int row = 0; row < visibleRows; row++) {
            int index = scroll + row;
            renderItem(graphics, font, items.get(index), y + row * rowH,
                    index == highlighted || (child != null && index == childIndex));
        }

        if (visibleRows < items.size()) {
            int thumbH = Math.max(8, h * visibleRows / items.size());
            int thumbY = y + (h - thumbH) * scroll / (items.size() - visibleRows);
            graphics.fill(x + w - 3, thumbY, x + w - 1, thumbY + thumbH, theme.colors().text());
        }
        if (child != null) {
            child.render(graphics, font, mouseX, mouseY);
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
        if (item.submenu() != null) {
            int arrowX = right - font.width(SUBMENU);
            theme.drawText(graphics, font, SUBMENU, arrowX, textY, color);
            right = arrowX - 4;
        }
        if (item.hint() != null) {
            int hintX = right - font.width(item.hint());
            theme.drawText(graphics, font, item.hint(), hintX, textY, theme.colors().textFaint());
            right = hintX - 4;
        }
        theme.drawText(graphics, font, UiDraw.fitText(font, item.text(), right - x - textX), x + textX, textY, color);
    }

    /** Whether this is over an item, also of a submenu. */
    private boolean contains(double mouseX, double mouseY) {
        return itemAt(mouseX, mouseY) >= 0 || (child != null && child.contains(mouseX, mouseY));
    }

    public void mouseClicked(MouseButtonEvent event) {
        if (child != null && child.contains(event.x(), event.y())) {
            child.mouseClicked(event);
            return;
        }
        int index = itemAt(event.x(), event.y());
        if (index < 0) {
            closeAll();
        } else if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            choose(index);
        }
    }

    public void mouseScrolled(double amount) {
        if (child != null) {
            child.mouseScrolled(amount);
            return;
        }
        scroll = Math.clamp(scroll - (int) Math.signum(amount), 0, items.size() - visibleRows);
        lastMouseX = Integer.MIN_VALUE; // A different item is under the mouse now.
    }

    public void keyPressed(KeyEvent event) {
        if (child != null) {
            if (child.child == null && (event.isEscape() || event.isLeft())) {
                child = null;
            } else {
                child.keyPressed(event);
            }
        } else if (event.isEscape()) {
            close();
        } else if (event.isRight() && items.get(highlighted).submenu() != null) {
            choose(highlighted);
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
        if (item.submenu() != null) {
            if (child != null && childIndex == index) {
                child = null;
            } else {
                openSubmenu(index);
            }
        } else if (checklist == null) {
            closeAll(); // First, since this may open another menu.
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
