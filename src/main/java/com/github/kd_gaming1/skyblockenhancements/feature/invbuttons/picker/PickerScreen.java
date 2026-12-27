package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorScreen;
import com.github.kd_gaming1.skyblockenhancements.ui.UiGraphic;
import com.github.kd_gaming1.skyblockenhancements.ui.UiScreen;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiModal;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiScrollArea;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiListRow;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiOptionRow;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiTextField;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Dialog of the button editor with a searchable list, and Cancel and a confirm button below it. */
public abstract class PickerScreen extends UiScreen {

    protected static final UiTheme THEME = ButtonEditorScreen.THEME;

    private static final int MAX_W = 240;
    private static final int MAX_H = 224;
    private static final int BUTTON_W = 43;
    private static final int GROUP_H = 13;

    private final Screen parent;
    private final Component searchHint;
    private final Component confirmText;

    private UiModal modal;
    private UiScrollArea list;
    private UiButton confirmButton;
    private int rowY;
    UiTextField searchField;
    protected String query = "";

    protected PickerScreen(Screen parent, Component title, Component searchHint, Component confirmText) {
        super(title);
        this.parent = parent;
        this.searchHint = searchHint;
        this.confirmText = confirmText;
    }

    /** Adds everything that matches {@link #query}, with {@link #addGroup}, {@link #addRow} and {@link #addHint}. */
    protected abstract void addRows();

    /** Shown at the right end of the title. */
    protected abstract Component info();

    protected abstract boolean canConfirm();

    /** Why {@link #canConfirm} is false, as the tooltip of the confirm button, or null for none. */
    protected Component confirmProblem() {
        return null;
    }

    /** Applies the choice. The screen closes by itself. */
    protected abstract void confirm();

    /** Width to keep free beside the search field, for {@link #addSearchControls}. */
    protected int searchControlsWidth() {
        return 0;
    }

    protected void addSearchControls(int x, int y) {}

    protected int maxQueryLength() {
        return 128;
    }

    /** After {@link #query} changed, which the list usually depends on. */
    protected void onTyped() {
        rebuildList(false);
    }

    /** Enter while typing. */
    protected void onEnter() {
        confirmAndClose();
    }

    // ── Widgets ────────────────────────────────────────────────────────────────

    @Override
    protected void init() {
        modal = UiModal.centered(width, height, Math.min(width - 16, MAX_W), Math.min(height - 16, MAX_H));
        int x = modal.x() + UiModal.PADDING;
        int w = modal.w() - 2 * UiModal.PADDING;
        int y = modal.y() + UiModal.HEADER_H;
        int extraW = searchControlsWidth();
        searchField = new UiTextField(
                x, y, w - (extraW > 0 ? extraW + UiTheme.GAP : 0), UiTheme.CONTROL_H, searchHint, searchHint, true);
        searchField.setMaxLength(maxQueryLength());
        searchField.setValue(query);
        searchField.setResponder(value -> {
            query = value;
            onTyped();
        });
        addRenderableWidget(searchField);
        addSearchControls(x + w - extraW, y);

        int footerY = modal.y() + modal.h() - UiModal.PADDING - UiTheme.CONTROL_H;
        int confirmX = x + w - BUTTON_W;
        confirmButton = addRenderableWidget(new UiButton(
                THEME, Variant.PRIMARY, confirmX, footerY, BUTTON_W, UiTheme.CONTROL_H, confirmText,
                this::confirmAndClose));
        addRenderableWidget(new UiButton(
                THEME, Variant.NEUTRAL, confirmX - BUTTON_W - 1, footerY, BUTTON_W, UiTheme.CONTROL_H,
                CommonComponents.GUI_CANCEL, this::onClose));
        rebuildList(true);
        setInitialFocus(searchField);
    }

    /** Call this after changing what the list shows. */
    protected void rebuildList(boolean keepScroll) {
        double scroll = keepScroll && list != null ? list.scrollAmount() : 0;
        if (list != null) {
            removeWidget(list);
        }
        int top = modal.y() + UiModal.HEADER_H + UiTheme.CONTROL_H + UiTheme.GAP;
        int bottom = modal.y() + modal.h() - UiModal.PADDING - UiTheme.CONTROL_H - UiTheme.GAP;
        list = new UiScrollArea(
                THEME, modal.x() + UiModal.PADDING, top, modal.w() - 2 * UiModal.PADDING, bottom - top, title);
        rowY = top;
        addRows();
        list.setContentHeight(rowY - top);
        addRenderableWidget(list);
        list.setScrollAmount(scroll);
        updateConfirm();
    }

    protected void updateConfirm() {
        confirmButton.active = canConfirm();
        Component problem = confirmButton.active ? null : confirmProblem();
        confirmButton.setTooltip(problem != null ? Tooltip.create(problem) : null);
    }

    private int rowWidth() {
        return list.getWidth() - UiScrollArea.SCROLLBAR_W - 3;
    }

    protected void addGroup(Component name) {
        list.addText(name.getVisualOrderText(), list.getX() + 1, rowY + 3, UiTheme.Colors::textMuted);
        rowY += GROUP_H;
    }

    protected <T extends AbstractWidget> T addRow(T row) {
        rowY += row.getHeight() + 1;
        return list.add(row);
    }

    protected UiOptionRow newRow(int h, Component name, Component info, boolean infoOn, Consumer<Boolean> onPress) {
        return new UiOptionRow(THEME, list.getX(), rowY, rowWidth(), h, name, info, infoOn, onPress);
    }

    /** Shows something without being a choice. */
    protected UiListRow newListRow(UiGraphic icon, Component name, Component info) {
        return new UiListRow(THEME, list.getX(), rowY, rowWidth(), icon, name, info, () -> {});
    }

    /** Something to do about the hint above it. */
    protected void addButton(Component text, Runnable onPress) {
        addRow(new UiButton(
                THEME, Variant.NEUTRAL, list.getX(), rowY, font.width(text) + 12, UiTheme.CONTROL_H, text, onPress));
        addGap();
    }

    protected void addGap() {
        rowY += UiTheme.GAP;
    }

    protected void addHint(Component text) {
        rowY += 3;
        for (FormattedCharSequence line : font.split(text, rowWidth() - 2)) {
            list.addText(line, list.getX() + 1, rowY, UiTheme.Colors::textMuted);
            rowY += 10;
        }
        rowY += UiTheme.GAP;
    }

    void scrollTo(UiOptionRow row) {
        list.setScrollAmount(row.getY() - list.getY() - (list.getHeight() - row.getHeight()) / 2.0);
    }

    void confirmAndClose() {
        if (canConfirm()) {
            confirm();
            onClose();
        }
    }

    // ── Screen ─────────────────────────────────────────────────────────────────

    @Override
    protected void renderBehind(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        modal.render(graphics, THEME, font, title, info(), width, height);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isConfirmation() && getFocused() == searchField) {
            // On 26.4 a field reached with the arrow keys needs Enter to start typing.
            if (!super.keyPressed(event)) {
                onEnter();
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    protected void goBack() {
        onClose();
        ButtonEditorScreen.canGoForwardTo(this, parent);
    }

    protected static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.invbuttons.picker." + key, args);
    }
}
