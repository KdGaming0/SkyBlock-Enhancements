package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.ui.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.UiModal;
import com.github.kd_gaming1.skyblockenhancements.ui.UiOptionRow;
import com.github.kd_gaming1.skyblockenhancements.ui.UiScrollArea;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTextField;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Dialog of the button editor with a searchable list, and Cancel and a confirm button below it. */
abstract class PickerScreen extends Screen {

    static final UiTheme THEME = ButtonEditorScreen.THEME;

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
    String query = "";

    PickerScreen(Screen parent, Component title, Component searchHint, Component confirmText) {
        super(title);
        this.parent = parent;
        this.searchHint = searchHint;
        this.confirmText = confirmText;
    }

    /** Adds everything that matches {@link #query}, with {@link #addGroup}, {@link #addRow} and {@link #addHint}. */
    abstract void addRows();

    /** Shown at the right end of the title. */
    abstract Component info();

    abstract boolean canConfirm();

    /** Applies the choice. The screen closes by itself. */
    abstract void confirm();

    /** Width to keep free beside the search field, for {@link #addSearchControls}. */
    int searchControlsWidth() {
        return 0;
    }

    void addSearchControls(int x, int y) {}

    /** Enter while typing. */
    void onEnter() {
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
        searchField.setMaxLength(128);
        searchField.setValue(query);
        searchField.setResponder(value -> {
            query = value;
            rebuildList(false);
        });
        addRenderableWidget(searchField);
        addSearchControls(x + w - extraW, y);

        int footerY = modal.y() + modal.h() - UiModal.PADDING - UiTheme.CONTROL_H;
        int confirmX = x + w - BUTTON_W;
        confirmButton = addRenderableWidget(new UiButton(
                THEME, Variant.PRIMARY, confirmX, footerY, BUTTON_W, UiTheme.CONTROL_H, confirmText,
                this::confirmAndClose));
        confirmButton.setEmphasized(true);
        addRenderableWidget(new UiButton(
                THEME, Variant.NEUTRAL, confirmX - BUTTON_W - 1, footerY, BUTTON_W, UiTheme.CONTROL_H,
                CommonComponents.GUI_CANCEL, this::onClose));
        rebuildList(true);
        setInitialFocus(searchField);
    }

    /** Call this after changing what the list shows. */
    void rebuildList(boolean keepScroll) {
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

    void updateConfirm() {
        confirmButton.active = canConfirm();
    }

    private int rowWidth() {
        return list.getWidth() - UiScrollArea.SCROLLBAR_W - 3;
    }

    void addGroup(Component name) {
        list.addText(name.getVisualOrderText(), list.getX() + 1, rowY + 3, THEME.colors().textMuted());
        rowY += GROUP_H;
    }

    UiOptionRow addRow(UiOptionRow row) {
        rowY += row.getHeight() + 1;
        return list.add(row);
    }

    UiOptionRow newRow(int h, Component name, Component info, boolean infoOn, java.util.function.Consumer<Boolean> onPress) {
        return new UiOptionRow(THEME, list.getX(), rowY, rowWidth(), h, name, info, infoOn, onPress);
    }

    void addGap() {
        rowY += UiTheme.GAP;
    }

    void addHint(Component text) {
        rowY += 3;
        for (FormattedCharSequence line : font.split(text, rowWidth() - 2)) {
            list.addText(line, list.getX() + 1, rowY, THEME.colors().textMuted());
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

    //? if >=26.4 {
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        renderFrame(graphics, font);
        super.extractRenderState(graphics);
    }
    //?} else {
    /*@Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        renderFrame(graphics, font);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }
    *///?}

    private void renderFrame(GuiGraphicsExtractor graphics, Font font) {
        modal.render(graphics, THEME, font, title, info(), width, height);
    }

    /** Ignores a list that was replaced while handling a click on it. */
    @Override
    public void setFocused(GuiEventListener listener) {
        if (listener == null || children().contains(listener)) {
            super.setFocused(listener);
        }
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
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.invbuttons.picker." + key, args);
    }
}
