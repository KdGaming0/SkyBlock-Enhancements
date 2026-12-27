package com.github.kd_gaming1.skyblockenhancements.ui.popup;

import com.github.kd_gaming1.skyblockenhancements.ui.UiColor;
import com.github.kd_gaming1.skyblockenhancements.ui.UiColor.Hsv;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiTextField;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiWidget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Pop-up for choosing any color, opened from a button made with {@code UiButton.withColor}. Changes are
 * reported while dragging. Enter or a click outside keeps the color, and Esc does not.
 *
 * <p>Like {@link UiPopupMenu}, the screen draws it last and, while it is open, sends it all input instead
 * of its widgets.
 */
public final class UiColorPicker {

    public interface Listener {

        /** Called for every change, with {@code 0xAARRGGBB}. The opacity is always full if it is not shown. */
        void onChange(int color);

        /** Called once at the end. If {@code keep} is false, the color from before must be restored. */
        void onClose(boolean keep);
    }

    private enum Part {
        NONE,
        SQUARE,
        HUE,
        OPACITY
    }

    /** Minecraft's dye colors. */
    private static final int[] DYES = {
        0xF9FFFE, 0x9D9D97, 0x474F52, 0x1D1D21, 0x835432, 0xB02E26, 0xF9801D, 0xFED83D,
        0x80C71F, 0x5E7C16, 0x169C9C, 0x3AB3DA, 0x3C44AA, 0x8932B8, 0xC74EBD, 0xF38BAA
    };

    private static final int PADDING = 4;
    private static final int CONTENT_W = 142;
    private static final int GAP = 5;
    private static final int SCREEN_MARGIN = 2;

    private static final int SQUARE_W = 124;
    private static final int SQUARE_H = 76;
    private static final int HUE_X = SQUARE_W + 4;
    private static final int HUE_W = CONTENT_W - HUE_X;
    private static final int OPACITY_H = 10;
    private static final int CHECKER = 4;

    private static final int DYE_COLUMNS = 8;
    private static final int DYE_W = 16;
    private static final int DYE_H = 12;
    private static final int DYE_GAP = 2;
    private static final int DYES_H = 2 * DYE_H + DYE_GAP;

    /** The old and the new color, half each. */
    private static final int COMPARE_W = 40;

    private static final int BLACK = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;

    private final UiTheme theme;
    private final Component fieldName;

    private Listener listener;
    private boolean withOpacity;
    private int oldColor;
    private Hsv hsv = new Hsv(0, 0, 0);
    private float opacity = 1;

    private UiTextField field;
    private boolean updatingField;
    private Part dragged = Part.NONE;
    /** What the arrow keys change. */
    private Part lastUsed = Part.SQUARE;

    /** The content, inside the padding. */
    private int x;
    private int y;

    /** The top row of the square, which only changes with the hue. */
    private final int[] squareColors = new int[SQUARE_W - 2];
    private float squareHue = Float.NaN;

    /** {@code fieldName} is narrated for the hex code field. */
    public UiColorPicker(UiTheme theme, Component fieldName) {
        this.theme = theme;
        this.fieldName = fieldName;
    }

    public boolean isOpen() {
        return listener != null;
    }

    /** Opens below {@code anchor}, or above it when there is no room there. */
    public void open(
            AbstractWidget anchor, int color, boolean withOpacity, Listener listener, int screenW, int screenH) {
        close();
        this.listener = listener;
        this.withOpacity = withOpacity;
        oldColor = withOpacity ? color : BLACK | color;
        dragged = Part.NONE;
        lastUsed = Part.SQUARE;

        int w = CONTENT_W + 2 * PADDING;
        int h = contentHeight() + 2 * PADDING;
        int left = Math.max(SCREEN_MARGIN, Math.min(anchor.getX(), screenW - w - SCREEN_MARGIN));
        int below = anchor.getY() + anchor.getHeight();
        int top = below + h <= screenH - SCREEN_MARGIN ? below : anchor.getY() - h;
        x = left + PADDING;
        y = Math.max(SCREEN_MARGIN, Math.min(top, screenH - h - SCREEN_MARGIN)) + PADDING;

        int fieldX = x + COMPARE_W + 4;
        field = new UiTextField(
                fieldX, bottomRowY(), x + CONTENT_W - fieldX, UiTheme.CONTROL_H, fieldName,
                Component.literal(withOpacity ? "#AARRGGBB" : "#RRGGBB"), false);
        field.setMaxLength(withOpacity ? 9 : 7);
        field.setResponder(this::onTyped);
        hsv = new Hsv(0, 0, 0);
        showColor(oldColor);
    }

    /** Closes and keeps the color, if this is open. */
    public void close() {
        finish(true);
    }

    private void finish(boolean keep) {
        if (listener == null) {
            return;
        }
        Listener closing = listener;
        listener = null;
        dragged = Part.NONE;
        field.setFocused(false);
        closing.onClose(keep);
    }

    // ── Color ──────────────────────────────────────────────────────────────────

    private int color() {
        return Math.round(opacity * 255) << 24 | hsv.toRgb();
    }

    /** Shows a color that did not come from the square and bars. */
    private void showColor(int color) {
        hsv = hsv.withRgb(color);
        opacity = (color >>> 24) / 255f;
        updateField();
    }

    private void pick(int color) {
        showColor(color);
        listener.onChange(color());
    }

    private void updateField() {
        updatingField = true;
        field.setValue(UiColor.toHex(color(), withOpacity));
        field.setInvalid(false);
        updatingField = false;
    }

    private void onTyped(String text) {
        if (updatingField) {
            return;
        }
        Integer typed = UiColor.parseHex(text, withOpacity);
        field.setInvalid(typed == null);
        if (typed != null) {
            hsv = hsv.withRgb(typed);
            opacity = (typed >>> 24) / 255f;
            listener.onChange(color());
        }
    }

    private void change(Hsv newHsv, float newOpacity) {
        hsv = newHsv;
        opacity = newOpacity;
        updateField();
        listener.onChange(color());
    }

    // ── Layout ─────────────────────────────────────────────────────────────────

    private int opacityY() {
        return y + SQUARE_H + GAP;
    }

    private int dyesY() {
        return opacityY() + (withOpacity ? OPACITY_H + GAP : 0);
    }

    private int bottomRowY() {
        return dyesY() + DYES_H + GAP;
    }

    private int contentHeight() {
        return bottomRowY() + UiTheme.CONTROL_H - y;
    }

    private static boolean isIn(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private Part partAt(double mouseX, double mouseY) {
        if (isIn(mouseX, mouseY, x, y, SQUARE_W, SQUARE_H)) {
            return Part.SQUARE;
        }
        if (isIn(mouseX, mouseY, x + HUE_X, y, HUE_W, SQUARE_H)) {
            return Part.HUE;
        }
        if (withOpacity && isIn(mouseX, mouseY, x, opacityY(), CONTENT_W, OPACITY_H)) {
            return Part.OPACITY;
        }
        return Part.NONE;
    }

    /** The dye at this position, or -1. */
    private int dyeAt(double mouseX, double mouseY) {
        for (int i = 0; i < DYES.length; i++) {
            if (isIn(mouseX, mouseY, dyeX(i), dyeY(i), DYE_W, DYE_H)) {
                return i;
            }
        }
        return -1;
    }

    private int dyeX(int index) {
        return x + index % DYE_COLUMNS * (DYE_W + DYE_GAP);
    }

    private int dyeY(int index) {
        return dyesY() + index / DYE_COLUMNS * (DYE_H + DYE_GAP);
    }

    private boolean isOverOldColor(double mouseX, double mouseY) {
        return isIn(mouseX, mouseY, x, bottomRowY(), COMPARE_W / 2, UiTheme.CONTROL_H);
    }

    // ── Rendering ──────────────────────────────────────────────────────────────

    public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.nextStratum();
        UiDraw.sprite(
                graphics, theme.popupCard(), x - PADDING, y - PADDING,
                CONTENT_W + 2 * PADDING, contentHeight() + 2 * PADDING);
        renderSquare(graphics);
        renderHue(graphics);
        if (withOpacity) {
            renderOpacity(graphics);
        }
        renderDyes(graphics, mouseX, mouseY);
        renderComparison(graphics);
        //? if >=26.4 {
        field.extractRenderState(graphics);
        //?} else {
        /*field.extractRenderState(graphics, mouseX, mouseY, 0);
        *///?}

        if (dragged != Part.NONE || partAt(mouseX, mouseY) != Part.NONE) {
            graphics.requestCursor(CursorTypes.CROSSHAIR);
        } else if (dyeAt(mouseX, mouseY) >= 0 || isOverOldColor(mouseX, mouseY)) {
            graphics.requestCursor(CursorTypes.POINTING_HAND);
        }
    }

    private void renderSquare(GuiGraphicsExtractor graphics) {
        if (squareHue != hsv.hue()) {
            squareHue = hsv.hue();
            for (int i = 0; i < squareColors.length; i++) {
                squareColors[i] = BLACK | UiColor.hsvToRgb(squareHue, i / (squareColors.length - 1f), 1);
            }
        }
        graphics.fill(x, y, x + SQUARE_W, y + SQUARE_H, BLACK);
        // Isolate the 122 vertical gradient slices on their own stratum to avoid O(N^2) overlap checks.
        graphics.nextStratum();
        for (int i = 0; i < squareColors.length; i++) {
            graphics.fillGradient(x + 1 + i, y + 1, x + 2 + i, y + SQUARE_H - 1, squareColors[i], BLACK);
        }
        graphics.nextStratum();
        int markerX = x + 1 + Math.round(hsv.saturation() * (SQUARE_W - 3));
        int markerY = y + 1 + Math.round((1 - hsv.brightness()) * (SQUARE_H - 3));
        graphics.fill(markerX - 3, markerY - 3, markerX + 4, markerY + 4, BLACK);
        graphics.fill(markerX - 2, markerY - 2, markerX + 3, markerY + 3, WHITE);
        graphics.fill(markerX - 1, markerY - 1, markerX + 2, markerY + 2, BLACK | hsv.toRgb());
    }

    private void renderHue(GuiGraphicsExtractor graphics) {
        int left = x + HUE_X;
        int right = left + HUE_W;
        int length = SQUARE_H - 2;
        graphics.fill(left, y, right, y + SQUARE_H, BLACK);
        for (int i = 0; i < 6; i++) {
            graphics.fillGradient(
                    left + 1, y + 1 + i * length / 6, right - 1, y + 1 + (i + 1) * length / 6,
                    fullColor(i / 6f), fullColor((i + 1) / 6f));
        }
        int markerY = y + 1 + Math.round(hsv.hue() * (length - 1));
        graphics.fill(left - 1, markerY - 2, right + 1, markerY + 3, BLACK);
        graphics.fill(left, markerY - 1, right, markerY + 2, WHITE);
        graphics.fill(left + 1, markerY, right - 1, markerY + 1, fullColor(hsv.hue()));
    }

    private static int fullColor(float hue) {
        return BLACK | UiColor.hsvToRgb(hue, 1, 1);
    }

    private void renderOpacity(GuiGraphicsExtractor graphics) {
        int top = opacityY();
        graphics.fill(x, top, x + CONTENT_W, top + OPACITY_H, BLACK);
        renderChecker(graphics, x + 1, top + 1, CONTENT_W - 2, OPACITY_H - 2);
        graphics.nextStratum();
        int length = CONTENT_W - 2;
        int rgb = hsv.toRgb();
        for (int i = 0; i < length; i++) {
            int alpha = Math.round(i * 255f / (length - 1));
            graphics.fill(x + 1 + i, top + 1, x + 2 + i, top + OPACITY_H - 1, alpha << 24 | rgb);
        }
        graphics.nextStratum();
        int markerX = x + 1 + Math.round(opacity * (length - 1));
        graphics.fill(markerX - 2, top - 1, markerX + 3, top + OPACITY_H + 1, BLACK);
        graphics.fill(markerX - 1, top, markerX + 2, top + OPACITY_H, WHITE);
    }

    /** Shows through see-through colors. */
    private static void renderChecker(GuiGraphicsExtractor graphics, int left, int top, int w, int h) {
        graphics.fill(left, top, left + w, top + h, 0xFF999999);
        for (int row = 0; row * CHECKER < h; row++) {
            for (int column = row % 2; column * CHECKER < w; column += 2) {
                int tileX = left + column * CHECKER;
                int tileY = top + row * CHECKER;
                graphics.fill(
                        tileX, tileY, Math.min(tileX + CHECKER, left + w), Math.min(tileY + CHECKER, top + h),
                        0xFF666666);
            }
        }
    }

    private void renderDyes(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int hovered = dragged == Part.NONE ? dyeAt(mouseX, mouseY) : -1;
        int current = hsv.toRgb();
        for (int i = 0; i < DYES.length; i++) {
            int left = dyeX(i);
            int top = dyeY(i);
            int border = DYES[i] == current ? theme.colors().accent() : i == hovered ? WHITE : BLACK;
            graphics.fill(left, top, left + DYE_W, top + DYE_H, border);
            graphics.fill(left + 1, top + 1, left + DYE_W - 1, top + DYE_H - 1, BLACK | DYES[i]);
        }
    }

    private void renderComparison(GuiGraphicsExtractor graphics) {
        int top = bottomRowY();
        int bottom = top + UiTheme.CONTROL_H;
        int middle = x + COMPARE_W / 2;
        graphics.fill(x, top, x + COMPARE_W, bottom, BLACK);
        if (withOpacity) {
            renderChecker(graphics, x + 1, top + 1, COMPARE_W - 2, UiTheme.CONTROL_H - 2);
        }
        graphics.fill(x + 1, top + 1, middle, bottom - 1, oldColor);
        graphics.fill(middle, top + 1, x + COMPARE_W - 1, bottom - 1, color());
    }

    // ── Input ──────────────────────────────────────────────────────────────────

    public void mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (!isIn(mouseX, mouseY, x - PADDING, y - PADDING,
                CONTENT_W + 2 * PADDING, contentHeight() + 2 * PADDING)) {
            finish(true);
            return;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return;
        }
        boolean onField = field.isMouseOver(mouseX, mouseY);
        focusField(onField);
        if (onField) {
            field.mouseClicked(event, doubleClick);
            return;
        }

        dragged = partAt(mouseX, mouseY);
        if (dragged != Part.NONE) {
            lastUsed = dragged;
            dragTo(mouseX, mouseY);
            return;
        }
        int dye = dyeAt(mouseX, mouseY);
        if (dye >= 0) {
            UiWidget.playClickSound();
            pick(color() & 0xFF000000 | DYES[dye]);
        } else if (isOverOldColor(mouseX, mouseY)) {
            UiWidget.playClickSound();
            pick(oldColor);
        }
    }

    public void mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragged != Part.NONE) {
            dragTo(event.x(), event.y());
        } else if (field.isFocused()) {
            field.mouseDragged(event, dragX, dragY);
        }
    }

    public void mouseReleased() {
        dragged = Part.NONE;
    }

    private void dragTo(double mouseX, double mouseY) {
        // One pixel of border on each side, and the last pixel is the full value.
        float down = progress(mouseY - y - 1, SQUARE_H - 3);
        switch (dragged) {
            case SQUARE -> change(
                    new Hsv(hsv.hue(), progress(mouseX - x - 1, SQUARE_W - 3), 1 - down), opacity);
            case HUE -> change(new Hsv(down, hsv.saturation(), hsv.brightness()), opacity);
            case OPACITY -> change(hsv, progress(mouseX - x - 1, CONTENT_W - 3));
            case NONE -> {}
        }
    }

    private static float progress(double position, int length) {
        return (float) Math.clamp(Math.floor(position) / length, 0, 1);
    }

    /** Leaving the field puts back a valid code. */
    private void focusField(boolean focused) {
        if (field.isFocused() != focused) {
            field.setFocused(focused);
            updateField();
        }
    }

    public void keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            finish(false);
        } else if (event.isConfirmation()) {
            finish(true);
        } else if (event.isCycleFocus()) {
            focusField(!field.isFocused());
        } else if (field.isFocused()) {
            field.keyPressed(event);
        } else if (event.isPaste()) {
            focusField(true);
            field.moveCursorToEnd(false);
            field.setHighlightPos(0);
            field.keyPressed(event);
        } else {
            nudge(
                    (event.isRight() ? 1 : 0) - (event.isLeft() ? 1 : 0),
                    (event.isDown() ? 1 : 0) - (event.isUp() ? 1 : 0),
                    event.hasShiftDown() ? 0.1f : 0.01f);
        }
    }

    /** Moves whatever was used last by a small step. */
    private void nudge(int right, int down, float step) {
        if (right == 0 && down == 0) {
            return;
        }
        switch (lastUsed) {
            case HUE -> change(
                    new Hsv(clamp(hsv.hue() + (right + down) * step), hsv.saturation(), hsv.brightness()), opacity);
            case OPACITY -> change(hsv, clamp(opacity + (right - down) * step));
            default -> change(
                    new Hsv(
                            hsv.hue(),
                            clamp(hsv.saturation() + right * step),
                            clamp(hsv.brightness() - down * step)),
                    opacity);
        }
    }

    private static float clamp(float value) {
        return Math.clamp(value, 0f, 1f);
    }

    public void charTyped(CharacterEvent event) {
        if (field.isFocused()) {
            field.charTyped(event);
        }
    }
}
