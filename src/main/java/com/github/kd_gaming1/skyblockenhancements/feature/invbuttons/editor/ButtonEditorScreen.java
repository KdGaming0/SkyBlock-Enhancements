package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ButtonIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.DockSlot;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.ResolvedButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Placement;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker.IconPickerScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ButtonImportExport;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ImportScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.InventoryButtonsMod;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.github.kdgaming0.enhancedui.UiDraw;
import com.github.kdgaming0.enhancedui.UiHistory;
import com.github.kdgaming0.enhancedui.UiScreen;
import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.dialog.UiConfirm;
import com.github.kdgaming0.enhancedui.layout.UiScrollArea;
import com.github.kdgaming0.enhancedui.layout.UiSidebar;
import com.github.kdgaming0.enhancedui.popup.UiPopupMenu;
import com.github.kdgaming0.enhancedui.popup.UiPopupMenu.Item;
import com.github.kdgaming0.enhancedui.widget.UiTextField;
import com.mojang.blaze3d.platform.InputConstants;
import eu.midnightdust.lib.config.MidnightConfigScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Visual editor for Inventory Buttons. This class lays out its parts and handles input. Edits live in
 * {@link ButtonEditorSession}, the preview is {@link EditorCanvas}, and the controls are in
 * {@link EditorToolbar} and the sidebar, which shows {@link ButtonInspector} for the selected button or
 * {@link PresetPanel} when there is none. {@link NewPresetPanel} replaces both while making a preset.
 */
public final class ButtonEditorScreen extends UiScreen {

    public static final UiTheme THEME = new UiTheme(() -> SkyblockEnhancementsConfig.menuTheme);

    private static final int STATUS_BAR_H = 16;
    private static final int SIDEBAR_W = UiSidebar.DEFAULT_W;

    private final ButtonEditorSession session;
    private final EditorCanvas canvas;
    private final EditorToolbar toolbar;
    private final ButtonInspector inspector;
    private final PresetPanel presetPanel;
    private final NewPresetPanel newPresetPanel;
    private final SuggestionList suggestions = new SuggestionList(THEME);

    private int canvasW;
    private int canvasBottom;
    private int sidebarX;
    /** Too narrow for the sidebar beside the preview, so it covers the canvas, and only when needed. */
    private boolean compact;
    private boolean sidebarVisible;
    /** Whether the preset panel was asked for; only matters while {@link #compact}. */
    private boolean presetPanelOpen;

    /** The text field to go on typing in after Undo or Redo, or null. */
    private String typedField;
    private long iconGeneration = ButtonIcons.getCacheGeneration();

    public ButtonEditorScreen(Screen parent) {
        super(THEME, text("title"), parent);
        this.session = new ButtonEditorSession(InventoryButtons.getStore().dataToEdit());
        this.canvas = new EditorCanvas(session);
        this.toolbar = new EditorToolbar(this, session, canvas);
        this.inspector = new ButtonInspector(this, session);
        this.presetPanel = new PresetPanel(this, session);
        this.newPresetPanel = new NewPresetPanel(this, session);
        this.presetPanelOpen = InventoryButtons.getStore().isReadOnly(); // It says so.
    }

    // ── Widgets ────────────────────────────────────────────────────────────────

    @Override
    protected void build() {
        suggestions.detach();
        sidebarX = width - SIDEBAR_W;
        compact = sidebarX < EditorCanvas.PREVIEW_W + 2 * EditorCanvas.PREVIEW_MARGIN;
        canvasW = compact ? width : sidebarX - 6;
        canvas.setPreviewOnly(isMakingPreset() ? newPresetPanel.startingButtons() : null);
        canvas.updatePreview();
        // The hints make way for docked rows, unless those do not fit either way.
        int canvasH = height - EditorToolbar.HEIGHT;
        int minCanvasH = canvas.previewHeight() + 2 * EditorCanvas.PREVIEW_MARGIN;
        int neededH = canvas.neededHeight();
        boolean statusBar = canvasH - STATUS_BAR_H >= (neededH <= canvasH ? neededH : minCanvasH);
        canvasBottom = statusBar ? height - STATUS_BAR_H : height;
        canvas.layout(canvasW, EditorToolbar.HEIGHT, canvasBottom);

        ShortcutButton selected = session.selected();
        Preset active = session.activePreset();
        boolean empty = active.buttons().isEmpty();
        sidebarVisible =
                !compact || isMakingPreset() || (!canvas.isHoldingButton() && (empty || selected != null || presetPanelOpen));

        toolbar.build(sidebarX, canvasW, compact);
        buildSidebar(selected, active);
    }

    private void buildSidebar(ShortcutButton selected, Preset active) {
        inspector.clear();
        presetPanel.clear();
        if (!sidebarVisible) {
            return;
        }
        UiScrollArea sidebar = new UiScrollArea(
                THEME, sidebarX, EditorToolbar.HEIGHT, SIDEBAR_W, height - EditorToolbar.HEIGHT, text("sidebar"));
        if (isMakingPreset()) {
            newPresetPanel.build(sidebar);
        } else if (selected != null) {
            inspector.build(sidebar, selected);
        } else {
            presetPanel.build(sidebar);
        }
        addArea(isMakingPreset() ? "new_preset" : selected != null ? selected.id() : active.id(), sidebar);
    }

    /** Undo can lead to another sidebar. Backspace would delete the button if that ended typing. */
    @Override
    protected void onBuilt() {
        if (typedField != null) {
            focusField(typedField);
            typedField = null;
        }
    }

    /** The sidebar keeps the icons it was built with, which can change when resource packs reload. */
    @Override
    public void tick() {
        super.tick();
        presetPanel.tick();
        if (iconGeneration != ButtonIcons.getCacheGeneration() && !canvas.isDragging() && !isPopupOpen()) {
            iconGeneration = ButtonIcons.getCacheGeneration();
            refresh(true);
        }
    }

    /** Nothing can be undone until the new preset is made or cancelled. */
    @Override
    protected UiHistory<?> history() {
        return isMakingPreset() ? null : session.history();
    }

    @Override
    protected void onHistoryMoved() {
        session.afterHistoryStep();
        EditBox field = focusedField();
        typedField = field != null ? controls().placeOf(field).key() : null;
    }

    @Override
    protected boolean hasUnsavedChanges() {
        return session.history().isDirty();
    }

    /** Suggests commands while typing in this field of the sidebar. */
    void completeCommands(UiTextField field) {
        suggestions.attach(field, CommandCompleter::suggest);
    }

    @Override
    public Component tip(String key) {
        return text("tip." + key);
    }

    EditorCanvas canvas() {
        return canvas;
    }

    // ── Rendering ──────────────────────────────────────────────────────────────

    @Override
    protected void renderBehind(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        toolbar.updateButtons();
        suggestions.update(focusedField());
        if (suggestions.isOpen() && !isPopupOpen()) {
            showPopup(suggestions, () -> {}, null);
        }
        canvas.setHighlighted(presetPanel.hoveredButtonId());
        canvas.render(graphics, font, mouseX, mouseY, canHoverCanvas(mouseX, mouseY));
        if (canvasBottom < height) {
            UiDraw.centeredText(
                    graphics, font, statusText(), 6, canvasBottom, canvasW - 12, STATUS_BAR_H, UiTheme.ON_DARK.textMuted());
        }
        if (sidebarVisible && compact) {
            graphics.nextStratum(); // The sidebar covers preview items here.
            graphics.fill(sidebarX - 3, EditorToolbar.HEIGHT, width, height, 0xF0101010);
        }
    }

    private boolean isOverCanvas(double mouseX, double mouseY) {
        return mouseY >= EditorToolbar.HEIGHT
                && mouseY < canvasBottom
                && mouseX < (sidebarVisible ? sidebarX : canvasW);
    }

    private boolean canHoverCanvas(int mouseX, int mouseY) {
        return !isPopupOpen() && !isMakingPreset() && isOverCanvas(mouseX, mouseY);
    }

    @Override
    protected void renderInFront(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (canHoverCanvas(mouseX, mouseY)) {
            canvas.renderTooltip(graphics, font, mouseX, mouseY);
        }
    }

    private Component statusText() {
        if (isMakingPreset()) {
            return text("status.new_preset");
        }
        if (canvas.isDragging()) {
            return text(canvas.willDock() ? "status.dock" : canvas.canDock() ? "status.drag" : "status.drag_free");
        }
        ShortcutButton selected = session.selected();
        if (selected == null) {
            return text("status.no_selection");
        }
        if (isNudged(selected)) {
            Docked docked = (Docked) selected.placement();
            return text("status.nudged", docked.offsetX(), docked.offsetY());
        }
        return text("status.shortcuts");
    }

    // ── Input ──────────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (canvas.isHoldingButton()) {
            return true; // Another mouse button was pressed during a drag.
        }
        boolean navigates = event.button() == InputConstants.MOUSE_BUTTON_4
                || event.button() == InputConstants.MOUSE_BUTTON_5;
        if (suggestions.isOpen() && !navigates && !suggestions.isOver(event)) {
            suggestions.close(); // The click is also for what is there.
        }
        if (super.mouseClicked(event, doubleClick) || isMakingPreset()) {
            return true;
        }
        boolean leftClick = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        boolean rightClick = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (!(leftClick || rightClick) || !isOverCanvas(event.x(), event.y())) {
            return false;
        }

        boolean closesPanel = compact && presetPanelOpen;
        presetPanelOpen = false;
        ResolvedButton hit = canvas.buttonAt(event.x(), event.y());
        if (hit != null) {
            session.select(hit.button().id());
            if (leftClick) {
                canvas.press(hit, event);
            }
            refresh();
            if (rightClick) {
                openMenuAt(event.x(), event.y(), buttonMenuItems(hit.button()));
            }
            return true;
        }
        DockSlot slot = canvas.slotAt(event.x(), event.y());
        if (rightClick) {
            session.clearSelection();
            refresh();
            openMenuAt(event.x(), event.y(), emptySpaceMenuItems(slot, event.x(), event.y()));
            return true;
        }
        if (slot != null) {
            addButtonAt(slot);
            return true;
        }
        if (session.selected() != null || closesPanel) {
            session.clearSelection();
            refresh();
            return true;
        }
        return false;
    }

    /** What the sidebar shows closes before the editor does. */
    @Override
    protected Runnable closeInner() {
        ShortcutButton selected = session.selected();
        if (isMakingPreset()) {
            closeNewPreset();
            return this::openNewPreset;
        }
        if (selected != null) {
            openPresetPanel();
            return () -> selectFromList(selected.id());
        }
        if (compact && presetPanelOpen) {
            presetPanelOpen = false;
            refresh();
            return this::openPresetPanel;
        }
        return null;
    }

    private List<Item> emptySpaceMenuItems(DockSlot slot, double mouseX, double mouseY) {
        List<Item> items = new ArrayList<>();
        items.add(Item.action(text("menu.add_here"), () -> {
            session.addFreeButton(canvas.placementAt(mouseX, mouseY), text("new_button").getString());
            showNewButton();
        }));
        if (slot != null) {
            items.add(Item.action(text("menu.add_docked"), () -> addButtonAt(slot)));
        }
        return items;
    }

    private List<Item> buttonMenuItems(ShortcutButton button) {
        boolean docked = button.placement() instanceof Docked;
        List<Item> items = new ArrayList<>();
        items.add(Item.action(text("menu.change_icon"), this::openIconPicker));
        items.add(Item.action(text("duplicate"), this::duplicateSelected).withHint(text("key.duplicate")));
        items.add(Item.action(text("menu.copy_style"), session::copyStyle).withDivider());
        items.add(Item.action(text("menu.paste_style"), () -> edit(session::pasteStyle))
                .enabledIf(session.canPasteStyle()));
        items.add(Item.action(
                        text(docked ? "menu.undock" : "menu.dock"),
                        () -> edit(docked ? this::undockSelected : () -> session.dockSelected(DockEdge.TOP)))
                .withDivider());
        if (isNudged(button)) {
            items.add(Item.action(text("menu.reset_nudge"), () -> edit(session::resetSelectedNudge)));
        }
        items.add(Item.action(text("delete"), this::deleteSelected)
                .withHint(text("key.delete"))
                .withDivider()
                .asDanger());
        return items;
    }

    private static boolean isNudged(ShortcutButton button) {
        return button.placement() instanceof Docked(_, _, _, int x, int y) && (x != 0 || y != 0);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (!canvas.isHoldingButton() || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseDragged(event, dragX, dragY);
        }
        canvas.drag(event);
        if (sidebarVisible && !canvas.willDock() && inspector.isShowingOtherAnchor()) {
            refresh();
        } else {
            inspector.syncOffsetFields();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (!canvas.isHoldingButton() || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseReleased(event);
        }
        boolean moved = canvas.isDragging();
        canvas.release(event);
        if (moved || compact) {
            refresh(); // The placement may have changed, and a compact panel is hidden while dragging.
        }
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return suggestions.passOn(() -> super.charTyped(event));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        suggestions.update(focusedField()); // Something may have been typed since the last frame.
        return suggestions.useKey(event) || suggestions.passOn(() -> useKey(event));
    }

    private boolean useKey(KeyEvent event) {
        if (isPopupOpen()) {
            return super.keyPressed(event);
        }
        if (canvas.isHoldingButton()) {
            if (event.isEscape()) {
                canvas.cancelDrag();
                refresh();
            }
            return true; // Other shortcuts would edit the layout in the middle of the drag.
        }
        if (isMakingPreset()) {
            if (event.isEscape()) {
                closeNewPreset();
                return true;
            }
            return super.keyPressed(event);
        }
        boolean typing = focusedField() != null;
        if (event.hasControlDown() && !event.hasAltDown()) {
            int letter = letterOf(event);
            if (letter == 'd' && !typing) {
                duplicateSelected();
                return true;
            }
            if (letter == 'n') {
                addButtonNearSelected();
                return true;
            }
        }
        if (focusedWidget() != null && (event.isLeft() || event.isRight() || event.isUp() || event.isDown())) {
            return super.keyPressed(event); // These belong to the control reached with Tab, not to the button.
        }
        if (!typing && session.selected() != null && handleSelectionKey(event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected void endTyping(KeyEvent event) {
        if (isMakingPreset()) {
            createPreset(); // Esc never gets here then.
        } else {
            super.endTyping(event);
        }
    }

    private boolean handleSelectionKey(KeyEvent event) {
        int step = event.hasShiftDown() ? 5 : 1;
        if (event.isLeft()) {
            nudgeSelected(-step, 0);
        } else if (event.isRight()) {
            nudgeSelected(step, 0);
        } else if (event.isUp()) {
            nudgeSelected(0, -step);
        } else if (event.isDown()) {
            nudgeSelected(0, step);
        } else if (event.key() == InputConstants.KEY_DELETE || event.key() == InputConstants.KEY_BACKSPACE) {
            deleteSelected();
        } else {
            return false;
        }
        return true;
    }

    // ── Actions ────────────────────────────────────────────────────────────────

    /** Adds to the edge of the selected button, or the top one. */
    void addButtonNearSelected() {
        ShortcutButton selected = session.selected();
        DockEdge edge = selected != null && selected.placement() instanceof Docked docked
                ? docked.edge()
                : DockEdge.TOP;
        addButtonAt(canvas.nextSlot(edge));
    }

    private void addButtonAt(DockSlot slot) {
        session.addButtonAt(slot.edge(), slot.row(), text("new_button").getString());
        showNewButton();
    }

    /** Shows the sidebar for a button that was just added, ready to type its name. */
    private void showNewButton() {
        inspector.resetTrigger();
        canvas.switchToShow(session.selected());
        HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.0f);
        refresh();
        EditBox name = focusField("label");
        if (name != null) {
            name.moveCursorToEnd(false);
            name.setHighlightPos(0); // Typing replaces the default name.
        }
    }

    void duplicateSelected() {
        edit(session::duplicateSelected);
    }

    void deleteSelected() {
        edit(session::deleteSelected);
    }

    private void nudgeSelected(int dx, int dy) {
        boolean wasNudged = isNudged(session.selected());
        session.nudgeSelected(dx, dy);
        inspector.syncOffsetFields();
        if (isNudged(session.selected()) != wasNudged) {
            refresh(); // Shows or hides Reset Nudge.
        }
    }

    /** Makes a docked button free, keeping its on-screen position. The caller refreshes. */
    void undockSelected() {
        ShortcutButton selected = session.selected();
        if (selected != null && selected.placement() instanceof Docked) {
            Placement free = canvas.anchorAtCurrentPosition(selected);
            session.editSelected(button -> button.withPlacement(free));
        }
    }

    /** Selects a button that the current preview may not show. */
    void selectFromList(String buttonId) {
        session.select(buttonId);
        if (session.selected() != null) { // Undo may have removed it since the mouse went back from it.
            canvas.switchToShow(session.selected());
        }
        refresh();
    }

    void openIconPicker() {
        ShortcutButton selected = session.selected();
        if (selected != null) {
            minecraft.gui.setScreen(new IconPickerScreen(
                    this, selected.icon(), icon -> session.editSelected(button -> button.withIcon(icon))));
        }
    }

    /** Deselects, which brings up the preset's own settings. */
    void openPresetPanel() {
        session.clearSelection();
        presetPanelOpen = true;
        refresh();
    }

    /** For {@link #compact}, where the panel is hidden until it is asked for. */
    void togglePresetPanel() {
        if (isShowingPresetPanel()) {
            presetPanelOpen = false;
            refresh();
        } else {
            openPresetPanel();
        }
    }

    boolean isShowingPresetPanel() {
        return sidebarVisible && !isMakingPreset() && session.selected() == null;
    }

    void showPreset(String presetId) {
        AbstractWidget focused = focusedWidget();
        boolean keepFocus = focused != null && focused == controls().find("preset_menu");
        session.selectPreset(presetId);
        presetPanelOpen = true;
        refresh();
        if (keepFocus) {
            focus(controls().find("preset_menu")); // The sidebar counts as a new one for another preset.
        }
    }

    boolean isMakingPreset() {
        return newPresetPanel.isOpen();
    }

    void openNewPreset() {
        if (!isMakingPreset()) {
            session.clearSelection();
            newPresetPanel.open();
            refresh();
        }
        focusField("new_preset_name");
    }

    void closeNewPreset() {
        newPresetPanel.close();
        refresh();
    }

    void createPreset() {
        newPresetPanel.create();
        presetPanelOpen = true;
        refresh();
    }

    /** From the clipboard, or from a layout of Inventory Buttons. */
    void openImport(InventoryButtonsMod.Layout layout) {
        minecraft.gui.setScreen(new ImportScreen(
                this, layout, session::presetDisplayName, session::hasOnlyTakenIslands, preset -> {
                    session.importPreset(preset);
                    presetPanelOpen = true;
                }));
    }

    /** Asks first, since a preset can be a lot of work and Undo is gone once the editor closes. */
    void deletePreset() {
        minecraft.gui.setScreen(UiConfirm.danger(
                THEME,
                this,
                text("delete_preset_title", session.activePreset().name()),
                text("delete_preset_message"),
                text("delete"),
                () -> edit(session::deleteActivePreset)));
    }

    void exportPreset() {
        minecraft.keyboardHandler.setClipboard(ButtonImportExport.export(session.activePreset()));
        HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.2f);
    }

    void switchTheme() {
        edit(() -> SkyblockEnhancementsConfig.setMenuTheme(
                THEME.mode().next(), parent instanceof MidnightConfigScreen));
    }

    /** The text field being typed in, or null. */
    private EditBox focusedField() {
        return focusedWidget() instanceof EditBox field ? field : null;
    }

    /** Focuses the sidebar's text field with this key. Returns null if there is none. */
    private EditBox focusField(String key) {
        if (!(controls().find(key) instanceof EditBox field)) {
            return null;
        }
        focus(field);
        return field;
    }

    void focusWidget(AbstractWidget control) {
        focus(control);
    }

    @Override
    public void onClose() {
        canvas.finishDrag(); // Another screen would otherwise swallow the mouse release.
        super.onClose();
    }

    void saveAndClose() {
        InventoryButtons.saveLayout(session.data(), session.openedPresetId());
        if (parent instanceof MidnightConfigScreen) {
            SkyblockEnhancementsConfig.keepInventoryButtonsOn();
        }
        HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.2f);
        leave();
    }

    static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.invbuttons.editor." + key, args);
    }
}
