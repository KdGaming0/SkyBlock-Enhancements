package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceTooltip;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceData;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.HeldKeys;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyleStore;
import com.github.kd_gaming1.skyblockenhancements.ui.UiScreen;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiControls;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiScrollArea;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiSidebar;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiColorPicker;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiPopupMenu.Item;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiPopupMenu;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.mojang.blaze3d.platform.InputConstants;
import eu.midnightdust.lib.config.MidnightConfigScreen;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Editor for the look of the price lines. This class lays out its parts and handles input. The unsaved style is in
 * {@link PriceEditorSession}, the tooltip is {@link PricePreview}, and {@link PriceEditorPanels} fills the sidebar.
 */
public final class PriceEditorScreen extends UiScreen implements UiSidebar.Host {

    static final UiTheme THEME =
            new UiTheme(SkyblockEnhancements.MOD_ID, () -> SkyblockEnhancementsConfig.menuTheme);

    private static final int TOOLBAR_H = 28;
    private static final int TOOLBAR_Y = 6;
    private static final int MARGIN = 6;
    private static final int SIZE = UiTheme.LARGE_CONTROL_H;
    private static final int ACTION_GAP = 2;
    /** Cancel and Save are not made smaller than this to keep the button for the theme. */
    private static final int MIN_ACTION_W = 60;
    /** The same for the button for Ctrl. Their texts still fit. */
    private static final int MIN_TEXT_ACTION_W = 44;
    /** The cards, and the scrollbar in the margin beside them. */
    private static final int SIDEBAR_W = UiSidebar.CARD_W + 6;
    /** With less space than this beside the sidebar, the preview goes above it. */
    private static final int MIN_PREVIEW_W = 236;
    private static final int MAX_PREVIEW_H = 110;
    /** How far the mouse has to move for a press on a line to become a drag. */
    private static final int DRAG_DISTANCE = 4;

    private final Screen parent;
    private final PriceStyleStore store;
    private final PriceEditorSession session;
    private final PricePreview preview;
    private final PriceEditorPanels panels;
    private final UiPopupMenu popup = new UiPopupMenu(THEME);
    private final UiColorPicker colorPicker = new UiColorPicker(THEME, text("color"));
    private final UiControls<AbstractWidget> controls = new UiControls<>();

    /** Opens the current popup again. */
    private Runnable reopenPopup;
    /** What {@link #goBack} left, the last one first. Doing anything else clears it. */
    private final Deque<Runnable> forward = new ArrayDeque<>();

    private UiScrollArea sidebar;
    /** What the sidebar shows, so it only keeps its scroll position while that stays the same. */
    private PriceLine sidebarLine;
    /** Where the settings for all lines were scrolled to, for coming back from a single one. */
    private double allLinesScroll;
    private UiButton undoButton;
    private UiButton redoButton;
    private UiButton saveButton;
    private UiButton heldButton;

    /** The line under a held mouse button, or null. */
    private PriceLine pressedLine;
    private double pressedY;
    private boolean dragging;

    /** {@code held} is the item in the player's hand, or empty. {@code inRift} is where the player is. */
    public PriceEditorScreen(Screen parent, PriceStyleStore store, PriceData data, ItemStack held, boolean inRift) {
        super(text("title"));
        this.parent = parent;
        this.store = store;
        this.session = new PriceEditorSession(store.get());
        this.preview = new PricePreview(session, data, held, inRift);
        this.panels = new PriceEditorPanels(this, session);
    }

    // ── Widgets ────────────────────────────────────────────────────────────────

    @Override
    protected void init() {
        popup.close();
        colorPicker.close();
        int sidebarX = width - SIDEBAR_W;
        int sidebarY = TOOLBAR_H;
        boolean compact = sidebarX < MIN_PREVIEW_W;
        if (compact) {
            sidebarX = (width - SIDEBAR_W) / 2;
            int previewH = Math.min(MAX_PREVIEW_H, (height - TOOLBAR_H) * 2 / 5);
            sidebarY += previewH;
            preview.setArea(0, TOOLBAR_H, width, previewH, true);
        } else {
            preview.setArea(0, TOOLBAR_H, sidebarX, height - TOOLBAR_H, false);
        }

        controls.clear();
        buildToolbar();
        double scroll = 0;
        if (sidebar != null) {
            if (sidebarLine == null) {
                allLinesScroll = sidebar.scrollAmount();
            }
            scroll = session.selected() == null
                    ? allLinesScroll
                    : session.selected() == sidebarLine ? sidebar.scrollAmount() : 0;
        }
        sidebarLine = session.selected();
        sidebar = new UiScrollArea(THEME, sidebarX, sidebarY, SIDEBAR_W, height - sidebarY, text("sidebar"));
        panels.build(sidebar);
        addRenderableWidget(sidebar);
        sidebar.setScrollAmount(scroll);
    }

    private void buildToolbar() {
        int x = MARGIN;
        for (PriceExample example : PriceExample.values()) {
            addPreviewButton(example.key(), example, x);
            x += SIZE + 1;
        }
        heldButton = addPreviewButton("example.held", preview.held(), x);
        x += SIZE + 1;
        updateHeldButton();
        x += MARGIN;
        int shiftW = font.width(text("shift")) + 10;
        addToolbarButton("shift", Variant.NEUTRAL, text("shift"), x, shiftW, () -> edit(() -> preview.setShiftOn(!preview.isShiftOn())))
                .setSelected(preview.isShiftOn());
        x += shiftW;

        int right = width - MARGIN;
        int historyW = 2 * SIZE + 1 + MARGIN;
        int ctrlW = font.width(text("ctrl")) + 10;
        // Without it the key can still be held.
        if (right - x - 1 - ctrlW - MARGIN - historyW - ACTION_GAP >= 2 * MIN_TEXT_ACTION_W) {
            addToolbarButton("ctrl", Variant.NEUTRAL, text("ctrl"), x + 1, ctrlW, () -> edit(() -> preview.setCtrlOn(!preview.isCtrlOn())))
                    .setSelected(preview.isCtrlOn());
            x += 1 + ctrlW;
        }
        x += MARGIN;
        int space = right - x - historyW - ACTION_GAP;
        int spaceWithTheme = space - SIZE - MARGIN;
        boolean showTheme = spaceWithTheme >= 2 * MIN_ACTION_W; // It can also be changed in the config.
        int actionW = Math.min((UiSidebar.CARD_W - ACTION_GAP) / 2, (showTheme ? spaceWithTheme : space) / 2);
        int saveX = right - actionW;
        int cancelX = saveX - ACTION_GAP - actionW;
        int undoX = cancelX - historyW;
        int themeX = undoX - MARGIN - SIZE;
        if (showTheme) {
            addToolbarButton("theme." + THEME.mode().name().toLowerCase(Locale.ROOT), Variant.NEUTRAL, text("theme"), themeX, SIZE, this::switchTheme)
                    .withPicture(THEME.modeIcon());
        }
        undoButton = addToolbarButton("undo", Variant.NEUTRAL, text("undo"), undoX, SIZE, this::undo)
                .withIcon(THEME.icon("undo"));
        redoButton = addToolbarButton("redo", Variant.NEUTRAL, text("redo"), undoX + SIZE + 1, SIZE, this::redo)
                .withIcon(THEME.icon("redo"));
        addToolbarButton("cancel", Variant.NEUTRAL, CommonComponents.GUI_CANCEL, cancelX, actionW, this::onClose);
        saveButton = addToolbarButton("save", Variant.PRIMARY, text("save"), saveX, actionW, this::saveAndClose);
        undoButton.setSilent(); // These three play their own sounds.
        redoButton.setSilent();
        saveButton.setSilent();
    }

    private UiButton addPreviewButton(String key, PreviewItem item, int x) {
        ItemStack icon = item.icon().isEmpty() ? new ItemStack(Items.BARRIER) : item.icon();
        UiButton button = addToolbarButton(
                key, Variant.NEUTRAL, Component.empty(), x, SIZE, () -> edit(() -> preview.show(item)));
        button.withItem(icon).setSelected(preview.isShown(item));
        return button;
    }

    /** The prices can still be downloading when the editor opens. */
    private void updateHeldButton() {
        heldButton.active = preview.canShowHeld();
        setTip(heldButton, heldButton.active ? "example.held" : "example.held.none");
    }

    private UiButton addToolbarButton(
            String key, Variant variant, Component name, int x, int w, Runnable onPress) {
        UiButton button = new UiButton(THEME, variant, x, TOOLBAR_Y, w, SIZE, name, onPress);
        setTip(button, key);
        controls.add(key, button);
        return addRenderableWidget(button);
    }

    /** Rebuilds every widget. A control reached with Tab keeps its focus, and so does a text field if {@code keepTyping}. */
    private void refresh(boolean keepTyping) {
        AbstractWidget focused = focusedWidget();
        UiControls.Place place = focused != null && (keepTyping || !(focused instanceof EditBox))
                ? controls.placeOf(focused)
                : null;
        PriceLine shown = sidebarLine;
        clearWidgets();
        clearFocus();
        init();
        if (place != null && (place.isInToolbar() || shown == sidebarLine)) {
            focus(controls.at(place));
        }
    }

    /** Vanilla calls this after another screen closes, and would move the focus to the toolbar. */
    @Override
    protected void rebuildWidgets() {
        refresh(false);
    }

    @Override
    public UiTheme theme() {
        return THEME;
    }

    @Override
    public UiControls<AbstractWidget> controls() {
        return controls;
    }

    @Override
    public void edit(Runnable change) {
        change.run();
        refresh(false);
    }

    @Override
    public void openPopup(AbstractWidget anchor, List<Item> items) {
        reopenPopup = () -> openPopup(anchor, items);
        popup.open(font, anchor, items, width, height);
    }

    /** The change is one undo step, however long the picker is open. */
    @Override
    public void openColorPicker(AbstractWidget anchor, int color, IntConsumer onChange) {
        session.beginLive();
        colorPicker.open(anchor, color, false, new UiColorPicker.Listener() {
            @Override
            public void onChange(int picked) {
                onChange.accept(picked);
            }

            @Override
            public void onClose(boolean keep) {
                session.endLive(keep);
            }
        }, width, height);
    }

    @Override
    public Component tip(String key) {
        return text("tip." + key);
    }

    static void setTip(AbstractWidget widget, String key) {
        widget.setTooltip(Tooltip.create(text("tip." + key)));
    }

    PricePreview preview() {
        return preview;
    }

    @Override
    protected boolean isPopupOpen() {
        return popup.isOpen() || colorPicker.isOpen();
    }

    String clipboard() {
        return minecraft.keyboardHandler.getClipboard();
    }

    void setClipboard(String text) {
        minecraft.keyboardHandler.setClipboard(text);
    }

    @Override
    public void tick() {
        super.tick();
        panels.tick();
    }

    // ── Rendering ──────────────────────────────────────────────────────────────

    @Override
    protected void renderBehind(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        undoButton.active = session.canUndo();
        redoButton.active = session.canRedo();
        saveButton.setEmphasized(session.isDirty());
        if (heldButton.active != preview.canShowHeld()) {
            updateHeldButton();
        }
        graphics.fill(0, 0, width, height, UiTheme.SCRIM);
        boolean canHover = !isPopupOpen() && !dragging && preview.isOver(mouseX, mouseY);
        preview.render(graphics, font, mouseX, mouseY, canHover, heldKeys());
    }

    /** None while they may be for typing or for going back with Tab. */
    private HeldKeys heldKeys() {
        return focusedWidget() == null && !isPopupOpen() ? HeldKeys.current(minecraft) : HeldKeys.NONE;
    }

    @Override
    protected void renderInFront(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (colorPicker.isOpen()) {
            colorPicker.render(graphics, mouseX, mouseY);
        } else if (popup.isOpen()) {
            popup.render(graphics, font, mouseX, mouseY);
        }
    }

    // ── Lines ──────────────────────────────────────────────────────────────────

    void openLine(PriceLine line) {
        session.select(line);
        preview.switchToShow(line);
        refresh(false);
    }

    void closeLine() {
        session.select(null);
        refresh(false);
    }

    /** The line that is being moved, or null. */
    PriceLine draggedLine() {
        return dragging ? pressedLine : null;
    }

    /** Becomes a click or a drag, depending on what the mouse does next. */
    void pressLine(PriceLine line, double mouseY) {
        pressedLine = line;
        pressedY = mouseY;
        dragging = false;
    }

    private void dragLine(double mouseY) {
        if (!dragging) {
            if (Math.abs(mouseY - pressedY) < DRAG_DISTANCE) {
                return;
            }
            dragging = true;
            session.beginLive();
            refresh(false);
        }
        AbstractWidget firstRow = controls.find(PriceEditorPanels.LINE_ROW);
        int index = Math.clamp(
                (long) Math.floor((mouseY - firstRow.getY()) / PriceLineRow.HEIGHT), 0, session.listedLines().size() - 1);
        if (session.listedLines().indexOf(pressedLine) != index) {
            PriceStyle moved = session.withListedLineAt(pressedLine, index);
            session.live(_ -> moved);
            refresh(false);
        }
    }

    private void releaseLine(boolean keep) {
        PriceLine line = pressedLine;
        boolean moved = dragging;
        pressedLine = null;
        dragging = false;
        if (moved) {
            session.endLive(keep);
            refresh(false);
        } else if (keep) {
            openLine(line);
        }
    }

    // ── Input ──────────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (pressedLine != null) {
            return true; // Another mouse button was pressed during a drag.
        }
        if (navigate(event)) {
            return true;
        }
        forward.clear();
        if (colorPicker.isOpen()) {
            colorPicker.mouseClicked(event, doubleClick);
            refreshIfColorPicked();
            return true;
        }
        if (popup.isOpen()) {
            popup.mouseClicked(event);
            return true;
        }
        if (getFocused() != sidebar) {
            setFocused(null);
        }
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !preview.isOver(event.x(), event.y())) {
            return false;
        }
        setFocused(null);
        PriceLine line = preview.lineAt(event.x(), event.y());
        if (line != null && line != session.selected()) {
            HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.0f);
            openLine(line);
        } else if (line == null && session.selected() != null) {
            closeLine();
        }
        return true;
    }

    private void refreshIfColorPicked() {
        if (!colorPicker.isOpen()) {
            refresh(false);
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (colorPicker.isOpen()) {
            colorPicker.mouseDragged(event, dragX, dragY);
            return true;
        }
        if (pressedLine != null) {
            dragLine(event.y());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        colorPicker.mouseReleased();
        if (pressedLine != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            releaseLine(true);
            return true;
        }
        return super.mouseReleased(event);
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
        if (preview.isOver(mouseX, mouseY)) {
            preview.scroll(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
        if (colorPicker.isOpen()) {
            colorPicker.keyPressed(event);
            refreshIfColorPicked();
            return true;
        }
        if (popup.isOpen()) {
            popup.keyPressed(event);
            return true;
        }
        if (pressedLine != null) {
            if (event.isEscape()) {
                releaseLine(false);
            }
            return true;
        }
        if (event.hasControlDown()) {
            // The letter on the key. key() is its position, which has other letters on other keyboard layouts.
            int letter = Character.toLowerCase(event.shortcutKey());
            if (letter == 'y' || (letter == 'z' && event.hasShiftDown())) {
                redo();
                return true;
            }
            if (letter == 'z') {
                undo();
                return true;
            }
        }
        if (focusedWidget() instanceof EditBox && (event.isEscape() || event.isConfirmation())) {
            // On 26.4 a field reached with the arrow keys needs Enter to start typing.
            if (event.isEscape() || !super.keyPressed(event)) {
                setFocused(null);
            }
            return true;
        }
        return super.keyPressed(event);
    }

    /** Popups first, then the settings of one line, and then the config screen, if the editor was opened there. */
    @Override
    protected void goBack() {
        if (colorPicker.isOpen()) {
            colorPicker.close();
            refresh(false);
        } else if (popup.isOpen()) {
            forward.push(reopenPopup);
            popup.close();
        } else if (session.selected() != null) {
            PriceLine line = session.selected();
            forward.push(() -> openLine(line));
            closeLine();
        } else if (parent != null) {
            onClose();
        }
    }

    @Override
    protected void goForward() {
        if (!isPopupOpen() && !forward.isEmpty()) {
            forward.pop().run();
        }
    }

    /** In the toolbar or the sidebar. */
    private AbstractWidget focusedWidget() {
        GuiEventListener focused = getFocused() == sidebar && sidebar != null ? sidebar.getFocused() : getFocused();
        return focused instanceof AbstractWidget widget ? widget : null;
    }

    private void focus(AbstractWidget control) {
        if (control != null && sidebar.children().contains(control)) {
            setFocused(sidebar);
            sidebar.setFocused(control);
        } else if (control != null) {
            setFocused(control);
        }
    }

    // ── Actions ────────────────────────────────────────────────────────────────

    private void undo() {
        if (session.canUndo()) {
            session.undo();
            HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 0.9f);
            refresh(true);
        }
    }

    private void redo() {
        if (session.canRedo()) {
            session.redo();
            HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.15f);
            refresh(true);
        }
    }

    private void switchTheme() {
        SkyblockEnhancementsConfig.setMenuTheme(THEME.mode().next(), parent instanceof MidnightConfigScreen);
        refresh(false);
    }

    /** Esc and Cancel both land here, and ask first if there are unsaved changes. */
    @Override
    public void onClose() {
        if (!session.isDirty()) {
            PriceTooltip.onEditorClosedWithoutSaving();
            minecraft.gui.setScreen(parent);
            return;
        }
        minecraft.gui.setScreen(new ConfirmScreen(
                discard -> {
                    if (discard) {
                        PriceTooltip.onEditorClosedWithoutSaving();
                        minecraft.gui.setScreen(parent);
                    } else {
                        minecraft.gui.setScreen(this);
                    }
                },
                text("discard_title"),
                text("discard_message"),
                text("discard_confirm"),
                text("discard_keep_editing")));
    }

    private void saveAndClose() {
        PriceStyle saved = session.style();
        store.save(saved);
        PriceTooltip.onStyleSaved(saved);
        SkyblockEnhancementsConfig.turnOnPriceTooltips(parent instanceof MidnightConfigScreen);
        HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.2f);
        minecraft.gui.setScreen(parent);
    }

    static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.price_editor." + key, args);
    }
}
