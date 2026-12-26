package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.ui.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiPopupMenu.Item;
import com.github.kd_gaming1.skyblockenhancements.ui.UiScrollArea;
import com.github.kd_gaming1.skyblockenhancements.ui.UiSegmentedControl;
import com.github.kd_gaming1.skyblockenhancements.ui.UiSegmentedControl.Segment;
import com.github.kd_gaming1.skyblockenhancements.ui.UiStepper;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTextField;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme.Colors;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Fills the editor's sidebar with cards from top to bottom. Most rows in a card have a label on the
 * left and a control on the right; {@link #nextRow()} moves on to the next one. The key of a control, which
 * is its {@code tip} if it has one, lets it keep the keyboard focus when the sidebar is rebuilt.
 */
final class SidebarBuilder {

    static final int CARD_W = 210;
    static final int CONTROL_H = UiTheme.CONTROL_H;

    private static final int PADDING = 5;
    private static final int LABEL_W = 50;
    private static final int TITLE_H = 16;

    /** Where controls start, and how wide a row of them is. */
    final int x;
    final int w = CARD_W - 2 * PADDING;
    int y;

    private int cardTop;

    private final ButtonEditorScreen screen;
    private final UiScrollArea area;
    private final Font font;

    SidebarBuilder(ButtonEditorScreen screen, UiScrollArea area) {
        this.screen = screen;
        this.area = area;
        this.font = screen.getFont();
        this.x = area.getX() + PADDING;
        this.y = area.getY() + 2;
    }

    int controlX() {
        return x + LABEL_W;
    }

    int controlW() {
        return w - LABEL_W;
    }

    void nextRow() {
        nextRow(CONTROL_H);
    }

    void nextRow(int height) {
        y += height + UiTheme.GAP;
    }

    /** Call this last, so the sidebar knows how far it can scroll. */
    void finish() {
        area.setContentHeight(y - area.getY() + UiTheme.GAP);
    }

    // ── Cards & text ───────────────────────────────────────────────────────────

    void beginCard() {
        startCard();
        y += PADDING;
    }

    private void startCard() {
        cardTop = y;
        screen.controls().beginCard();
    }

    /** {@code info} is shown at the right end of the title. */
    void beginCard(Component title, Component info) {
        startCard();
        area.addText(title.getVisualOrderText(), x + 1, y + PADDING, Colors::text);
        int infoX = x + w - 1 - font.width(info);
        area.addText(info.getVisualOrderText(), infoX, y + PADDING, Colors::textMuted);
        y += TITLE_H;
    }

    void endCard() {
        int height = y - cardTop + PADDING - UiTheme.GAP;
        area.addCard(area.getX(), cardTop, CARD_W, height);
        y = cardTop + height + UiTheme.GAP;
    }

    void label(Component text) {
        labelAt(text, x + 1);
    }

    /** A label centered beside a control taller than usual. */
    void label(Component text, int rowHeight) {
        area.addText(text.getVisualOrderText(), x + 1, UiDraw.textY(y, rowHeight), Colors::text);
    }

    void labelAt(Component text, int labelX) {
        area.addText(text.getVisualOrderText(), labelX, UiDraw.textY(y, CONTROL_H), Colors::text);
    }

    /** Cuts the text if it is wider than {@code maxWidth}. */
    void labelAt(Component text, int labelX, int maxWidth) {
        labelAt(UiDraw.fitText(font, text, maxWidth), labelX);
    }

    void paragraph(Component text) {
        for (FormattedCharSequence line : font.split(text, w - 2)) {
            area.addText(line, x + 1, y, Colors::textMuted);
            y += 10;
        }
        y += UiTheme.GAP;
    }

    /** A heading within a card, with a line explaining it. */
    void group(Component title, Component explanation) {
        area.addText(title.getVisualOrderText(), x + 1, y, Colors::text);
        area.addText(explanation.getVisualOrderText(), x + 1, y + 10, Colors::textMuted);
        y += 21;
    }

    void divider() {
        area.addLine(x, y, w);
        y += 1 + UiTheme.GAP + 1;
    }

    // ── Controls ───────────────────────────────────────────────────────────────

    <T extends AbstractWidget> T add(String key, T widget) {
        screen.controls().add(key, widget);
        return area.add(widget);
    }

    UiButton button(Variant variant, Component text, int buttonX, int width, String tip, Runnable onPress) {
        UiButton button = add(tip, new UiButton(
                ButtonEditorScreen.THEME, variant, buttonX, y, width, CONTROL_H, text, onPress));
        ButtonEditorScreen.setTip(button, tip);
        return button;
    }

    /** A square button showing an icon from the theme; {@code name} is narrated. */
    UiButton iconButton(Variant variant, String icon, Component name, int buttonX, String tip, Runnable onPress) {
        return button(variant, name, buttonX, CONTROL_H, tip, onPress)
                .withIcon(ButtonEditorScreen.THEME.icon(icon));
    }

    /** Width of a button that fits its text. */
    int widthFor(Component text) {
        return font.width(text) + 10;
    }

    UiButton dropdown(Component current, String tip, Supplier<List<Item>> items) {
        return dropdown(current, tip, controlW(), items);
    }

    /** Looks like a dropdown, but opens a screen to choose from. */
    void picker(Component current, String tip, Runnable open) {
        button(Variant.NEUTRAL, current, controlX(), controlW(), tip, open).asDropdown();
    }

    UiButton dropdown(Component current, String tip, int width, Supplier<List<Item>> items) {
        UiButton[] button = new UiButton[1];
        button[0] = button(
                        Variant.NEUTRAL,
                        current,
                        controlX(),
                        width,
                        tip,
                        () -> screen.openPopup(button[0], items.get()))
                .asDropdown();
        return button[0];
    }

    void segments(
            String key,
            Component name,
            int segmentsX,
            int width,
            List<Segment> segments,
            int selected,
            IntConsumer pick) {
        add(key, new UiSegmentedControl(
                ButtonEditorScreen.THEME, segmentsX, y, width, CONTROL_H, name, segments, selected, index -> screen.edit(() -> pick.accept(index))));
    }

    /** A button that opens the color picker. {@code preview} is called for every change made there. */
    void color(int value, IntConsumer preview) {
        UiButton[] button = new UiButton[1];
        button[0] = button(
                        Variant.NEUTRAL,
                        Component.empty(),
                        controlX(),
                        controlW(),
                        "color",
                        () -> screen.openColorPicker(button[0], value, color -> {
                            button[0].setColor(color);
                            preview.accept(color);
                        }))
                .withColor(value);
    }

    UiStepper stepper(
            Component name, int stepperX, int value, int min, int max, int step, String tip, IntConsumer onChange) {
        UiStepper stepper = add(tip, new UiStepper(
                ButtonEditorScreen.THEME, stepperX, y, 50, CONTROL_H, name, value, min, max, step, onChange));
        ButtonEditorScreen.setTip(stepper, tip);
        return stepper;
    }

    UiTextField field(
            Component name,
            int fieldX,
            int width,
            Component placeholder,
            int maxLength,
            String value,
            String tip,
            Consumer<String> onEdit) {
        UiTextField field = new UiTextField(
                fieldX, y, width, CONTROL_H, name, placeholder, false);
        field.setMaxLength(maxLength);
        field.setValue(value);
        field.setResponder(onEdit);
        ButtonEditorScreen.setTip(field, tip);
        return add(tip, field);
    }
}
