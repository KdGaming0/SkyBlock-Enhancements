package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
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
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiScreen;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiControls;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiScrollArea;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiSidebar;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiColorPicker;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiPopupMenu;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiPopupMenu.Item;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiSuggestionList;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiTextField;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.mojang.blaze3d.platform.InputConstants;
import eu.midnightdust.lib.config.MidnightConfigScreen;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Visual editor for Inventory Buttons. This class lays out its parts and handles input. Edits live in
 * {@link ButtonEditorSession}, the preview is {@link EditorCanvas}, and the controls are in
 * {@link EditorToolbar} and the sidebar, which shows {@link ButtonInspector} for the selected button or
 * {@link PresetPanel} when there is none. {@link NewPresetPanel} replaces both while making a preset.
 */
public final class ButtonEditorScreen extends UiScreen implements UiSidebar.Host {

    public static final UiTheme THEME =
            new UiTheme(SkyblockEnhancements.MOD_ID, () -> SkyblockEnhancementsConfig.menuTheme);

    private static final int STATUS_BAR_H = 16;
    /** The cards, and the scrollbar in the margin beside them. */
    private static final int SIDEBAR_W = UiSidebar.CARD_W + 6;

    private final Screen parent;
    private final ButtonEditorSession session;
    private final EditorCanvas canvas;
    private final EditorToolbar toolbar;
    private final ButtonInspector inspector;
    private final PresetPanel presetPanel;
    private final NewPresetPanel newPresetPanel;
    private final UiPopupMenu popup = new UiPopupMenu(THEME);
    private final UiColorPicker colorPicker = new UiColorPicker(THEME, text("color"));

    private final UiSuggestionList suggestions = new UiSuggestionList(THEME);

    private boolean checklistOpen;
    /** Opens the current popup again. */
    private Runnable reopenPopup;
    /** What {@link #goBack} left, the last one first. Doing anything else clears it. */
    private final Deque<Runnable> forward = new ArrayDeque<>();

    private int canvasW;
    private int canvasBottom;
    private int sidebarX;
    /** Too narrow for the sidebar beside the preview, so it covers the canvas, and only when needed. */
    private boolean compact;
    private boolean sidebarVisible;
    /** Whether the preset panel was asked for; only matters while {@link #compact}. */
    private boolean presetPanelOpen;

    private UiScrollArea sidebar;
    /** What the sidebar shows, so it only keeps its scroll position while that stays the same. */
    private String sidebarContent;
    private final UiControls<AbstractWidget> controls = new UiControls<>();
    private long iconGeneration = ButtonIcons.getCacheGeneration();

    public ButtonEditorScreen(Screen parent) {
        super(text("title"));
        this.parent = parent;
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
    protected void init() {
        popup.close();
        suggestions.detach();
        checklistOpen = false;
        colorPicker.close();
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

        controls.clear();
        toolbar.build(sidebarX, canvasW, compact);
        buildSidebar(selected, active);
    }

    private void buildSidebar(ShortcutButton selected, Preset active) {
        inspector.clear();
        presetPanel.clear();
        String content = isMakingPreset() ? "new_preset" : selected != null ? selected.id() : active.id();
        double scroll = sidebar != null && content.equals(sidebarContent) ? sidebar.scrollAmount() : 0;
        sidebarContent = content;
        sidebar = new UiScrollArea(
                THEME, sidebarX, EditorToolbar.HEIGHT, SIDEBAR_W, height - EditorToolbar.HEIGHT, text("sidebar"));
        if (!sidebarVisible) {
            return;
        }
        if (isMakingPreset()) {
            newPresetPanel.build(sidebar);
        } else if (selected != null) {
            inspector.build(sidebar, selected);
        } else {
            presetPanel.build(sidebar);
        }
        add(sidebar);
        sidebar.setScrollAmount(scroll);
    }

    /**
     * Rebuilds every widget from the session. Use this instead of calling {@link #init()} directly. A
     * control reached with Tab keeps its focus, so the next arrow key does not move the button instead.
     */
    void refresh() {
        refresh(false);
    }

    /** {@code keepTyping} also leaves the focus on a text field. */
    private void refresh(boolean keepTyping) {
        AbstractWidget focused = focusedWidget();
        boolean typing = focused instanceof EditBox;
        UiControls.Place place = focused != null && (keepTyping || !typing)
                ? controls.placeOf(focused)
                : null;
        String content = sidebarContent;
        clearWidgets();
        clearFocus();
        init();
        if (place == null) {
            return;
        }
        if (place.isInToolbar() || content.equals(sidebarContent)) {
            focusWidget(controls.at(place));
        } else if (typing) {
            focusField(place.key());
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

    /** Vanilla calls this after another screen closes, and would move the focus to the toolbar. */
    @Override
    protected void rebuildWidgets() {
        refresh();
    }

    @Override
    public UiControls<AbstractWidget> controls() {
        return controls;
    }

    <T extends AbstractWidget> T add(T widget) {
        return addRenderableWidget(widget);
    }

    @Override
    public void openPopup(AbstractWidget anchor, List<Item> items) {
        showPopup(() -> popup.open(font, anchor, items, width, height));
    }

    /** For a menu of actions, see {@link UiPopupMenu#openActions}. */
    void openActions(AbstractWidget anchor, List<Item> items) {
        showPopup(() -> popup.openActions(font, anchor, items, width, height));
    }

    private void openMenuAt(MouseButtonEvent event, List<Item> items) {
        showPopup(() -> popup.openAt(font, (int) event.x(), (int) event.y(), items, width, height));
    }

    private void showPopup(Runnable open) {
        reopenPopup = () -> showPopup(open);
        open.run();
    }

    /**
     * For choosing several things, see {@link UiPopupMenu#openChecklist}. The result shows once it closes.
     * {@code key} is that of the button {@code anchor}. Closing replaces it, so opening again presses the new one.
     */
    void openChecklist(String key, AbstractWidget anchor, Supplier<List<Item>> items) {
        popup.openChecklist(font, anchor, items, width, height);
        checklistOpen = true;
        reopenPopup = () -> {
            if (controls.find(key) instanceof UiButton button) {
                button.press();
            }
        };
    }

    /** Suggests commands while typing in this field of the sidebar. */
    void completeCommands(UiTextField field) {
        suggestions.attach(field, CommandCompleter::suggest);
    }

    private void refreshIfChecklistClosed() {
        if (checklistOpen && !popup.isOpen()) {
            refresh();
        }
    }

    /** The change is one undo step, however long the picker is open. {@code preview} gets every color. */
    @Override
    public void openColorPicker(AbstractWidget anchor, int color, IntConsumer preview) {
        session.beginLiveEdit();
        colorPicker.open(anchor, color, false, new UiColorPicker.Listener() {
            @Override
            public void onChange(int picked) {
                preview.accept(picked);
            }

            @Override
            public void onClose(boolean keep) {
                if (keep) {
                    session.commitLiveEdit();
                } else {
                    session.cancelLiveEdit();
                }
            }
        }, width, height);
    }

    /** Shows the result once the color picker has closed. */
    private void refreshIfColorPicked() {
        if (!colorPicker.isOpen()) {
            refresh();
        }
    }

    @Override
    protected boolean isPopupOpen() {
        return popup.isOpen() || colorPicker.isOpen() || suggestions.isOpen();
    }

    @Override
    public UiTheme theme() {
        return THEME;
    }

    @Override
    public Component tip(String key) {
        return text("tip." + key);
    }

    static void setTip(AbstractWidget widget, String key) {
        widget.setTooltip(Tooltip.create(text("tip." + key)));
    }

    EditorCanvas canvas() {
        return canvas;
    }

    // ── Rendering ──────────────────────────────────────────────────────────────

    @Override
    protected void renderBehind(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        toolbar.updateButtons();
        suggestions.update(focusedField());
        graphics.fill(0, 0, width, height, UiTheme.SCRIM);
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
        if (colorPicker.isOpen()) {
            colorPicker.render(graphics, mouseX, mouseY);
        } else if (popup.isOpen()) {
            popup.render(graphics, font, mouseX, mouseY);
        } else if (suggestions.isOpen()) {
            suggestions.render(graphics, font, mouseX, mouseY, width, height);
        } else if (canHoverCanvas(mouseX, mouseY)) {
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
        if (navigate(event)) {
            return true;
        }
        forward.clear();
        if (suggestions.isOpen() && suggestions.mouseClicked(event)) {
            return true;
        }
        if (colorPicker.isOpen()) {
            colorPicker.mouseClicked(event, doubleClick);
            refreshIfColorPicked();
            return true;
        }
        if (popup.isOpen()) {
            popup.mouseClicked(event);
            refreshIfChecklistClosed();
            return true;
        }
        if (canvas.isHoldingButton()) {
            return true; // Another mouse button was pressed during a drag.
        }
        if (getFocused() != sidebar) {
            setFocused(null); // Or the arrow keys would stay with the toolbar after picking a button.
        }
        if (super.mouseClicked(event, doubleClick) || isMakingPreset()) {
            return true;
        }
        boolean leftClick = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        boolean rightClick = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (!(leftClick || rightClick) || !isOverCanvas(event.x(), event.y())) {
            return false;
        }

        setFocused(null);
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
                openMenuAt(event, buttonMenuItems(hit.button()));
            }
            return true;
        }
        DockSlot slot = canvas.slotAt(event.x(), event.y());
        if (rightClick) {
            session.clearSelection();
            refresh();
            openMenuAt(event, emptySpaceMenuItems(slot, event.x(), event.y()));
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

    /** Popups first, then what the sidebar shows, and then the config screen, if the editor was opened there. */
    @Override
    protected void goBack() {
        if (canvas.isHoldingButton()) {
            return;
        }
        ShortcutButton selected = session.selected();
        if (suggestions.isOpen()) {
            suggestions.close();
        } else if (colorPicker.isOpen()) {
            colorPicker.close();
            refresh();
        } else if (popup.isOpen()) {
            Runnable reopenSubmenu = popup.closeSubmenu();
            if (reopenSubmenu != null) {
                forward.push(reopenSubmenu);
            } else {
                forward.push(reopenPopup);
                popup.close();
                refreshIfChecklistClosed();
            }
        } else if (isMakingPreset()) {
            forward.push(this::openNewPreset);
            closeNewPreset();
        } else if (selected != null) {
            forward.push(() -> selectFromList(selected.id()));
            openPresetPanel();
        } else if (compact && presetPanelOpen) {
            forward.push(this::openPresetPanel);
            presetPanelOpen = false;
            refresh();
        } else if (parent != null) {
            onClose();
        }
    }

    @Override
    protected void goForward() {
        if (!canvas.isHoldingButton() && !forward.isEmpty()) {
            forward.pop().run();
        }
    }

    /** For a screen that was left with the back button of the mouse. */
    public static void canGoForwardTo(Screen left, Screen parent) {
        if (parent instanceof ButtonEditorScreen editor) {
            editor.forward.push(() -> editor.minecraft.gui.setScreen(left));
        }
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

    /** Makes a change and shows the result. */
    @Override
    public void edit(Runnable change) {
        change.run();
        refresh();
    }

    private static boolean isNudged(ShortcutButton button) {
        return button.placement() instanceof Docked(_, _, _, int x, int y) && (x != 0 || y != 0);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (colorPicker.isOpen()) {
            colorPicker.mouseDragged(event, dragX, dragY);
            return true;
        }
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
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (colorPicker.isOpen()) {
            return true;
        }
        if (popup.isOpen()) {
            popup.mouseScrolled(scrollY);
            return true;
        }
        if (suggestions.isOpen()) {
            suggestions.mouseScrolled(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        colorPicker.mouseReleased();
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
        if (colorPicker.isOpen()) {
            colorPicker.charTyped(event);
            return true;
        }
        return popup.isOpen() || super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        forward.clear();
        suggestions.update(focusedField()); // Something may have been typed since the last frame.
        if (suggestions.keyPressed(event)) {
            return true;
        }
        if (colorPicker.isOpen()) {
            colorPicker.keyPressed(event);
            refreshIfColorPicked();
            return true;
        }
        if (popup.isOpen()) {
            popup.keyPressed(event);
            refreshIfChecklistClosed();
            return true;
        }
        if (canvas.isHoldingButton()) {
            if (event.isEscape()) {
                canvas.cancelDrag();
                refresh();
            }
            return true; // Other shortcuts would edit the layout in the middle of the drag.
        }
        boolean typing = focusedField() != null;
        if (isMakingPreset()) {
            if (event.isEscape()) {
                closeNewPreset();
                return true;
            }
            if (event.isConfirmation() && typing) {
                if (!super.keyPressed(event)) {
                    createPreset();
                }
                return true;
            }
            return super.keyPressed(event);
        }
        if (event.hasControlDown()) {
            // The letter on the key. key() is its position, which has other letters on other keyboard layouts.
            int letter = Character.toLowerCase(event.shortcutKey());
            if (letter == 'y' || (letter == 'z' && event.hasShiftDown())) {
                performRedo();
                return true;
            }
            if (letter == 'z') {
                performUndo();
                return true;
            }
            if (letter == 'd' && !typing) {
                duplicateSelected();
                return true;
            }
            if (letter == 'n') {
                addButtonNearSelected();
                return true;
            }
        }
        if (typing && (event.isEscape() || event.isConfirmation())) {
            // On 26.4 a field reached with the arrow keys needs Enter to start typing.
            if (event.isEscape() || !super.keyPressed(event)) {
                setFocused(null);
            }
            return true;
        }
        if (focusedControl() != null && (event.isLeft() || event.isRight() || event.isUp() || event.isDown())) {
            return super.keyPressed(event); // These belong to the control reached with Tab, not to the button.
        }
        if (!typing && session.selected() != null && handleSelectionKey(event)) {
            return true;
        }
        return super.keyPressed(event);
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
        canvas.switchToShow(session.selected());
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
        boolean keepFocus = focused != null && focused == controls.find("preset_menu");
        session.selectPreset(presetId);
        presetPanelOpen = true;
        refresh();
        if (keepFocus) {
            focusWidget(controls.find("preset_menu")); // The sidebar counts as a new one for another preset.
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
        minecraft.gui.setScreen(new ConfirmScreen(
                delete -> {
                    if (delete) {
                        session.deleteActivePreset();
                    }
                    minecraft.gui.setScreen(this);
                },
                text("delete_preset_title", session.activePreset().name()),
                text("delete_preset_message"),
                text("delete"),
                CommonComponents.GUI_CANCEL));
    }

    void exportPreset() {
        minecraft.keyboardHandler.setClipboard(ButtonImportExport.export(session.activePreset()));
        HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.2f);
    }

    void switchTheme() {
        SkyblockEnhancementsConfig.setMenuTheme(THEME.mode().next(), parent instanceof MidnightConfigScreen);
        refresh();
    }

    void performUndo() {
        if (session.canUndo()) {
            session.undo();
            HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 0.9f);
            refresh(true); // Backspace would delete the button if this ended typing.
        }
    }

    void performRedo() {
        if (session.canRedo()) {
            session.redo();
            HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.15f);
            refresh(true); // Backspace would delete the button if this ended typing.
        }
    }

    /** The text field being typed in, or null. */
    private EditBox focusedField() {
        return focusedWidget() instanceof EditBox field ? field : null;
    }

    /** The control reached with Tab, other than a text field, or null. */
    private AbstractWidget focusedControl() {
        AbstractWidget focused = focusedWidget();
        return focused instanceof EditBox ? null : focused;
    }

    /** In the toolbar or the sidebar. */
    private AbstractWidget focusedWidget() {
        GuiEventListener focused = getFocused() == sidebar ? sidebar.getFocused() : getFocused();
        return focused instanceof AbstractWidget widget ? widget : null;
    }

    /** Focuses the sidebar's text field with this key. Returns null if there is none. */
    private EditBox focusField(String key) {
        if (!(controls.find(key) instanceof EditBox field)) {
            return null;
        }
        focusWidget(field);
        return field;
    }

    void focusWidget(AbstractWidget control) {
        if (control != null && sidebar.children().contains(control)) {
            setFocused(sidebar);
            sidebar.setFocused(control);
        } else if (control != null) {
            setFocused(control);
        }
    }

    /** Esc and Cancel both land here, and ask first if there are unsaved edits. */
    @Override
    public void onClose() {
        canvas.finishDrag(); // The confirmation would otherwise swallow the mouse release.
        if (!session.isDirty()) {
            minecraft.gui.setScreen(parent);
            return;
        }
        minecraft.gui.setScreen(new ConfirmScreen(
                discard -> minecraft.gui.setScreen(discard ? parent : this),
                text("discard_title"),
                text("discard_message"),
                text("discard_confirm"),
                text("discard_keep_editing")));
    }

    void saveAndClose() {
        InventoryButtons.saveLayout(session.data(), session.openedPresetId());
        if (parent instanceof MidnightConfigScreen) {
            SkyblockEnhancementsConfig.keepInventoryButtonsOn();
        }
        HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.2f);
        minecraft.gui.setScreen(parent);
    }

    static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.invbuttons.editor." + key, args);
    }
}
