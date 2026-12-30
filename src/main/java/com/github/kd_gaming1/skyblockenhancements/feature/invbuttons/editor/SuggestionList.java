package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kdgaming0.enhancedui.UiDraw;
import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.popup.UiPopup;
import com.github.kdgaming0.enhancedui.popup.UiPopupMenu;
import com.github.kdgaming0.enhancedui.widget.UiTextField;
import com.github.kdgaming0.enhancedui.widget.UiWidget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * Suggestions below a text field while typing in it, or after clicking in it. Unlike with {@link UiPopupMenu}, the
 * field keeps the input: the screen offers it to this list first, and uses {@link #passOn} for the rest. Tab or a
 * click takes a suggestion. Enter does not, since what was typed can already be complete.
 */
final class SuggestionList implements UiPopup {

    private static final int ROW_H = 12;
    private static final int MAX_ROWS = 8;
    private static final int TEXT_X = 4;
    private static final int SCROLLBAR_SPACE = 4;
    private static final int FRAME = 3;
    private static final int SCREEN_MARGIN = FRAME + 1;

    private final UiTheme theme;
    private final SuggestionState state = new SuggestionState(Minecraft.getInstance(), Util::getMillis);
    private UiTextField field;
    /** Gets the text and the position of the cursor in it. */
    private BiFunction<String, Integer, CompletableFuture<Suggestions>> source;

    private String lastText = "";
    private int lastCursor;
    private boolean wasFocused;
    private boolean hidden;

    private int scroll;
    private int lastMouseX;
    private int lastMouseY;

    private int x;
    private int y;
    private int w;
    private int visibleRows;
    private List<Suggestion> cachedShown;
    private int cachedTextWidth = -1;
    private Component[] cachedFittedTexts;

    SuggestionList(UiTheme theme) {
        this.theme = theme;
    }

    /** Waits for typing in {@code newField}. */
    void attach(UiTextField newField, BiFunction<String, Integer, CompletableFuture<Suggestions>> newSource) {
        detach();
        field = newField;
        source = newSource;
        wasFocused = false;
        remember();
    }

    /** Call this when the field is gone. */
    void detach() {
        close();
        field = null;
        source = null;
    }

    @Override
    public boolean isOpen() {
        return !hidden && !shown().isEmpty();
    }

    /** Runs {@code input} as if this was closed, for what the field or the screen has to handle. */
    boolean passOn(BooleanSupplier input) {
        hidden = true;
        try {
            return input.getAsBoolean();
        } finally {
            hidden = false;
        }
    }

    @Override
    public void close() {
        state.clear();
        cachedShown = null;
        cachedFittedTexts = null;
    }

    private List<Suggestion> shown() {
        return state.shown();
    }

    private void remember() {
        lastText = field.getValue();
        lastCursor = field.getCursorPosition();
    }

    /** Call this every frame and before {@link #keyPressed}, with the field that is being typed in, or null. */
    void update(Object focused) {
        if (field == null) {
            return;
        }
        boolean changed = !field.getValue().equals(lastText) || field.getCursorPosition() != lastCursor;
        boolean isFocused = focused == field;
        // Not when reached with Tab, which would then take a suggestion instead of going on.
        boolean clicked = isFocused && !wasFocused && Minecraft.getInstance().getLastInputType().isMouse();
        wasFocused = isFocused;
        remember();
        if (!isFocused) {
            close();
        } else if (changed || clicked) {
            if (field.getHighlighted().isEmpty()) {
                state.ask(source, lastText, lastCursor);
            } else {
                close();
            }
        }
        if (!isOpen()) {
            lastMouseX = Integer.MIN_VALUE;
        }
    }

    private void take(int index) {
        Suggestion suggestion = shown().get(index);
        int cursor = suggestion.getRange().getStart() + suggestion.getText().length();
        field.setValue(suggestion.apply(lastText));
        field.setCursorPosition(cursor);
        field.setHighlightPos(cursor);
        remember();
        close();
        UiWidget.playClickSound();
    }

    // ── Drawing ────────────────────────────────────────────────────────────────

    @Override
    public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Font font = Minecraft.getInstance().font;
        layout(graphics.guiWidth(), graphics.guiHeight());
        // Only a moving mouse takes the highlight, so it does not fight the arrow keys.
        if (mouseX != lastMouseX || mouseY != lastMouseY) {
            boolean first = lastMouseX == Integer.MIN_VALUE;
            lastMouseX = mouseX;
            lastMouseY = mouseY;
            int hovered = first ? -1 : rowAt(mouseX, mouseY);
            if (hovered >= 0) {
                state.highlight(hovered);
            }
        }
        int h = visibleRows * ROW_H;
        UiDraw.sprite(graphics, theme.popupCard(), x - FRAME, y - FRAME, w + 2 * FRAME, h + 2 * FRAME);
        List<Suggestion> items = shown();
        boolean scrolls = visibleRows < items.size();
        int textMaxW = w - 2 * TEXT_X - (scrolls ? SCROLLBAR_SPACE : 0);
        if (items != cachedShown || textMaxW != cachedTextWidth || cachedFittedTexts == null) {
            cachedShown = items;
            cachedTextWidth = textMaxW;
            cachedFittedTexts = new Component[items.size()];
        }
        for (int row = 0; row < visibleRows; row++) {
            int index = scroll + row;
            int rowY = y + row * ROW_H;
            boolean active = index == state.highlighted();
            if (active) {
                graphics.fill(x, rowY, x + w, rowY + ROW_H, theme.colors().hoverFill());
            }
            Component text = cachedFittedTexts[index];
            if (text == null) {
                text = UiDraw.fitText(font, Component.literal(items.get(index).getText()), textMaxW);
                cachedFittedTexts[index] = text;
            }
            theme.drawText(graphics, font, text, x + TEXT_X, UiDraw.textY(rowY, ROW_H),
                    active ? theme.colors().textStrong() : theme.colors().text());
        }
        if (scrolls) {
            int thumbH = Math.max(8, h * visibleRows / shown().size());
            int thumbY = y + (h - thumbH) * scroll / (shown().size() - visibleRows);
            graphics.fill(x + w - 3, thumbY, x + w - 1, thumbY + thumbH, theme.colors().text());
        }
    }

    /** Below the field, or above it if there is more room. */
    private void layout(int screenW, int screenH) {
        w = field.getWidth() - 2 * FRAME;
        x = Math.max(SCREEN_MARGIN, Math.min(field.getX() + FRAME, screenW - w - SCREEN_MARGIN));
        int wanted = Math.min(MAX_ROWS, shown().size());
        int bottom = field.getY() + field.getHeight();
        int roomBelow = screenH - bottom - SCREEN_MARGIN - FRAME;
        int roomAbove = field.getY() - SCREEN_MARGIN - FRAME;
        boolean below = roomBelow >= wanted * ROW_H || roomBelow >= roomAbove;
        visibleRows = Math.clamp((below ? roomBelow : roomAbove) / ROW_H, 1, wanted);
        y = below ? bottom + FRAME : field.getY() - FRAME - visibleRows * ROW_H;
        scrollToHighlighted();
        scroll = Math.clamp(scroll, 0, shown().size() - visibleRows);
    }

    private void scrollToHighlighted() {
        int highlighted = state.highlighted();
        scroll = Math.clamp(scroll, Math.max(0, highlighted - visibleRows + 1), highlighted);
    }

    private int rowAt(double mouseX, double mouseY) {
        if (mouseX < x || mouseX >= x + w || mouseY < y || mouseY >= y + visibleRows * ROW_H) {
            return -1;
        }
        return scroll + (int) ((mouseY - y) / ROW_H);
    }

    // ── Input ──────────────────────────────────────────────────────────────────

    boolean isOver(MouseButtonEvent event) {
        return rowAt(event.x(), event.y()) >= 0;
    }

    @Override
    public void mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int index = rowAt(event.x(), event.y());
        if (index < 0) {
            close();
        } else if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            take(index);
        }
    }

    /** The highlight goes along, so that Tab never takes something that cannot be seen. */
    @Override
    public void mouseScrolled(double amount) {
        scroll = Math.clamp(scroll - (int) Math.signum(amount), 0, Math.max(0, shown().size() - visibleRows));
        int hovered = rowAt(lastMouseX, lastMouseY);
        state.highlight(hovered >= 0
                ? hovered
                : Math.clamp(state.highlighted(), scroll, scroll + Math.max(1, visibleRows) - 1));
    }

    @Override
    public void keyPressed(KeyEvent event) {
        useKey(event);
    }

    /** Returns whether the key was for the list. All others are for the field. */
    boolean useKey(KeyEvent event) {
        if (!isOpen()) {
            // It was meant for the suggestions that are about to come, not for leaving the field.
            return event.isCycleFocus() && state.isWaiting();
        }
        if (event.isEscape()) {
            close();
        } else if (event.isUp() || event.isDown()) {
            state.highlight(Math.floorMod(state.highlighted() + (event.isUp() ? -1 : 1), shown().size()));
        } else if (event.isCycleFocus()) {
            take(state.highlighted());
        } else {
            return false;
        }
        return true;
    }
}
