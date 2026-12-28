package com.github.kd_gaming1.skyblockenhancements.ui.layout;

import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme.Colors;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiPopupMenu.Item;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiSegmentedControl;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiSegmentedControl.Segment;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiStepper;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiTextField;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Fills the sidebar of an editor with cards from top to bottom. Most rows in a card have a label on the
 * left and a control on the right; {@link #nextRow()} moves on to the next one. The key of a control, which
 * is its {@code tip} if it has one, lets it keep the keyboard focus when the sidebar is rebuilt.
 */
public final class UiSidebar {

    /** The screen with the sidebar. */
    public interface Host {

        UiTheme theme();

        Font getFont();

        UiControls<AbstractWidget> controls();

        /** Makes a change and shows the result. */
        void edit(Runnable change);

        void openPopup(AbstractWidget anchor, List<Item> items);

        /** {@code preview} gets every color while the picker is open. */
        void openColorPicker(AbstractWidget anchor, int color, IntConsumer preview);

        /** The tooltip of the control with this key. */
        Component tip(String key);
    }

    public static final int CARD_W = 210;
    public static final int CONTROL_H = UiTheme.CONTROL_H;

    private static final int PADDING = 5;
    private static final int LABEL_W = 50;
    private static final int TITLE_H = 16;

    /** Where controls start, and how wide a row of them is. */
    public final int x;
    public final int w = CARD_W - 2 * PADDING;
    public int y;

    private int cardTop;
    /** Where the controls of the current card start. */
    private int labelW = LABEL_W;

    private final Host host;
    private final UiScrollArea area;
    private final Font font;

    public UiSidebar(Host host, UiScrollArea area) {
        this.host = host;
        this.area = area;
        this.font = host.getFont();
        this.x = area.getX() + PADDING;
        this.y = area.getY() + 2;
    }

    public int controlX() {
        return x + labelW;
    }

    public int controlW() {
        return w - labelW;
    }

    public void nextRow() {
        nextRow(CONTROL_H);
    }

    public void nextRow(int height) {
        y += height + UiTheme.GAP;
    }

    /** Call this last, so the sidebar knows how far it can scroll. */
    public void finish() {
        area.setContentHeight(y - area.getY() + UiTheme.GAP);
    }

    // ── Cards & text ───────────────────────────────────────────────────────────

    public void beginCard() {
        startCard();
        y += PADDING;
    }

    private void startCard() {
        cardTop = y;
        labelW = LABEL_W;
        host.controls().beginCard();
    }

    /** {@code info} is shown at the right end of the title. */
    public void beginCard(Component title, Component info) {
        startCard();
        area.addText(title.getVisualOrderText(), x + 1, y + PADDING, Colors::text);
        int infoX = x + w - 1 - font.width(info);
        area.addText(info.getVisualOrderText(), infoX, y + PADDING, Colors::textMuted);
        y += TITLE_H;
    }

    /** Makes room for longer labels in the current card. Call this before adding its rows. */
    public void setLabelWidth(int width) {
        labelW = width;
    }

    public void endCard() {
        int height = y - cardTop + PADDING - UiTheme.GAP;
        area.addCard(area.getX(), cardTop, CARD_W, height);
        y = cardTop + height + UiTheme.GAP;
    }

    public void label(Component text) {
        labelAt(text, x + 1);
    }

    /** A label centered beside a control taller than usual. */
    public void label(Component text, int rowHeight) {
        area.addText(text.getVisualOrderText(), x + 1, UiDraw.textY(y, rowHeight), Colors::text);
    }

    public void labelAt(Component text, int labelX) {
        area.addText(text.getVisualOrderText(), labelX, UiDraw.textY(y, CONTROL_H), Colors::text);
    }

    /** Cuts the text if it is wider than {@code maxWidth}. */
    public void labelAt(Component text, int labelX, int maxWidth) {
        labelAt(UiDraw.fitText(font, text, maxWidth), labelX);
    }

    public void paragraph(Component text) {
        for (FormattedCharSequence line : font.split(text, w - 2)) {
            area.addText(line, x + 1, y, Colors::textMuted);
            y += 10;
        }
        y += UiTheme.GAP;
    }

    /** A heading within a card, with a line explaining it. */
    public void group(Component title, Component explanation) {
        area.addText(title.getVisualOrderText(), x + 1, y, Colors::text);
        area.addText(explanation.getVisualOrderText(), x + 1, y + 10, Colors::textMuted);
        y += 21;
    }

    public void divider() {
        area.addLine(x, y, w);
        y += 1 + UiTheme.GAP + 1;
    }

    // ── Controls ───────────────────────────────────────────────────────────────

    public <T extends AbstractWidget> T add(String key, T widget) {
        host.controls().add(key, widget);
        return area.add(widget);
    }

    public UiButton button(Variant variant, Component text, int buttonX, int width, String tip, Runnable onPress) {
        UiButton button = add(tip, new UiButton(
                host.theme(), variant, buttonX, y, width, CONTROL_H, text, onPress));
        setTip(button, tip);
        return button;
    }

    /** A square button showing an icon from the theme; {@code name} is narrated. */
    public UiButton iconButton(Variant variant, String icon, Component name, int buttonX, String tip, Runnable onPress) {
        return button(variant, name, buttonX, CONTROL_H, tip, onPress)
                .withIcon(host.theme().icon(icon));
    }

    /** Width of a button that fits its text. */
    public int widthFor(Component text) {
        return font.width(text) + 10;
    }

    public UiButton dropdown(Component current, String tip, Supplier<List<Item>> items) {
        return dropdown(current, tip, controlW(), items);
    }

    /** Looks like a dropdown, but opens a screen to choose from. */
    public void picker(Component current, String tip, Runnable open) {
        button(Variant.NEUTRAL, current, controlX(), controlW(), tip, open).asDropdown();
    }

    public UiButton dropdown(Component current, String tip, int width, Supplier<List<Item>> items) {
        return dropdown(current, controlX(), width, tip, items);
    }

    public UiButton dropdown(Component current, int buttonX, int width, String tip, Supplier<List<Item>> items) {
        UiButton[] button = new UiButton[1];
        button[0] = button(
                        Variant.NEUTRAL,
                        current,
                        buttonX,
                        width,
                        tip,
                        () -> host.openPopup(button[0], items.get()))
                .asDropdown();
        return button[0];
    }

    public void segments(
            String key,
            Component name,
            int segmentsX,
            int width,
            List<Segment> segments,
            int selected,
            IntConsumer pick) {
        add(key, new UiSegmentedControl(
                host.theme(), segmentsX, y, width, CONTROL_H, name, segments, selected, index -> host.edit(() -> pick.accept(index))));
    }

    /** A button that opens the color picker. {@code preview} is called for every change made there. */
    public void color(int value, IntConsumer preview) {
        color(value, controlX(), controlW(), "color", preview);
    }

    public void color(int value, int buttonX, int width, String tip, IntConsumer preview) {
        UiButton[] button = new UiButton[1];
        button[0] = button(
                        Variant.NEUTRAL,
                        Component.empty(),
                        buttonX,
                        width,
                        tip,
                        () -> host.openColorPicker(button[0], value, color -> {
                            button[0].setColor(color);
                            preview.accept(color);
                        }))
                .withColor(value);
    }

    public UiStepper stepper(
            Component name, int stepperX, int value, int min, int max, int step, String tip, IntConsumer onChange) {
        UiStepper stepper = add(tip, new UiStepper(
                host.theme(), stepperX, y, 50, CONTROL_H, name, value, min, max, step, onChange));
        setTip(stepper, tip);
        return stepper;
    }

    public UiTextField field(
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
        setTip(field, tip);
        return add(tip, field);
    }

    private void setTip(AbstractWidget widget, String key) {
        widget.setTooltip(Tooltip.create(host.tip(key)));
    }
}
