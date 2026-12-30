package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceTooltip;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceData;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.HeldKeys;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyleStore;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.github.kdgaming0.enhancedui.UiHistory;
import com.github.kdgaming0.enhancedui.UiScreen;
import com.github.kdgaming0.enhancedui.UiTexts;
import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.layout.UiScrollArea;
import com.github.kdgaming0.enhancedui.layout.UiSidebar;
import com.github.kdgaming0.enhancedui.layout.UiToolbar.Side;
import com.github.kdgaming0.enhancedui.layout.UiToolbar;
import com.github.kdgaming0.enhancedui.widget.UiButton.Variant;
import com.github.kdgaming0.enhancedui.widget.UiButton;
import com.mojang.blaze3d.platform.InputConstants;
import eu.midnightdust.lib.config.MidnightConfigScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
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
public final class PriceEditorScreen extends UiScreen {

    static final UiTheme THEME = new UiTheme(() -> SkyblockEnhancementsConfig.menuTheme);

    private static final int GROUP_GAP = 6;
    private static final int ACTION_GAP = 2;
    /** Cancel and Save are not made smaller than this to keep the button for the theme. */
    private static final int MIN_ACTION_W = 60;
    private static final int MAX_ACTION_W = 104;
    private static final int THEME_W = UiTheme.LARGE_CONTROL_H + 1 + GROUP_GAP;
    /** Undo and Redo with the space around them, and what is between Cancel and Save. */
    private static final int HISTORY_W = 2 * (UiTheme.LARGE_CONTROL_H + 1 + GROUP_GAP + ACTION_GAP);
    private static final int SIDEBAR_W = UiSidebar.DEFAULT_W;
    /** With less space than this beside the sidebar, the preview goes above it. */
    private static final int MIN_PREVIEW_W = 236;
    private static final int MAX_PREVIEW_H = 110;

    private final PriceStyleStore store;
    private final PriceEditorSession session;
    private final PricePreview preview;
    private final PriceEditorPanels panels;

    private UiButton saveButton;
    private UiButton heldButton;

    /** {@code held} is the item in the player's hand, or empty. {@code inRift} is where the player is. */
    public PriceEditorScreen(Screen parent, PriceStyleStore store, PriceData data, ItemStack held, boolean inRift) {
        super(THEME, text("title"), parent);
        this.store = store;
        this.session = new PriceEditorSession(store.get());
        this.preview = new PricePreview(session, data, held, inRift);
        this.panels = new PriceEditorPanels(this, session);
    }

    // ── Widgets ────────────────────────────────────────────────────────────────

    @Override
    protected void build() {
        int sidebarX = width - SIDEBAR_W;
        int sidebarY = UiToolbar.HEIGHT;
        boolean compact = sidebarX < MIN_PREVIEW_W;
        if (compact) {
            sidebarX = (width - SIDEBAR_W) / 2;
            int previewH = Math.min(MAX_PREVIEW_H, (height - UiToolbar.HEIGHT) * 2 / 5);
            sidebarY += previewH;
            preview.setArea(0, UiToolbar.HEIGHT, width, previewH, true);
        } else {
            preview.setArea(0, UiToolbar.HEIGHT, sidebarX, height - UiToolbar.HEIGHT, false);
        }

        buildToolbar();
        UiScrollArea sidebar =
                new UiScrollArea(THEME, sidebarX, sidebarY, SIDEBAR_W, height - sidebarY, text("sidebar"));
        panels.build(sidebar);
        PriceLine selected = session.selected();
        addArea(selected == null ? "all_lines" : "line." + selected.name(), sidebar);
    }

    private void buildToolbar() {
        UiToolbar toolbar = new UiToolbar(this);
        for (PriceExample example : PriceExample.values()) {
            addPreviewButton(toolbar, example.key(), example);
        }
        heldButton = addPreviewButton(toolbar, "example.held", preview.held());
        updateHeldButton();
        toolbar.gap(Side.LEFT);
        toolbar.button(Side.LEFT, "shift", Variant.NEUTRAL, text("shift"), 0,
                () -> edit(() -> preview.setShiftOn(!preview.isShiftOn()))).setSelected(preview.isShiftOn());
        int ctrlW = UiButton.widthFor(font, text("ctrl")) + ACTION_GAP;
        // Without it the key can still be held.
        if (toolbar.space() - ctrlW - HISTORY_W >= 2 * UiButton.widthFor(font, CommonComponents.GUI_CANCEL)) {
            toolbar.button(Side.LEFT, "ctrl", Variant.NEUTRAL, text("ctrl"), 0,
                    () -> edit(() -> preview.setCtrlOn(!preview.isCtrlOn()))).setSelected(preview.isCtrlOn());
        }

        int space = toolbar.space() - HISTORY_W;
        boolean showTheme = space - THEME_W >= 2 * MIN_ACTION_W; // It can also be changed in the config.
        int actionW = Math.min(MAX_ACTION_W, (showTheme ? space - THEME_W : space) / 2);
        saveButton = toolbar.button(Side.RIGHT, "save", Variant.PRIMARY, UiTexts.SAVE, actionW, this::saveAndClose);
        saveButton.setSilent(); // Plays its own sound.
        toolbar.button(Side.RIGHT, "cancel", Variant.NEUTRAL, CommonComponents.GUI_CANCEL, actionW, this::onClose);
        toolbar.gap(Side.RIGHT);
        toolbar.history(Side.RIGHT);
        if (showTheme) {
            toolbar.gap(Side.RIGHT);
            toolbar.theme(Side.RIGHT, () -> SkyblockEnhancementsConfig.setMenuTheme(
                    THEME.mode().next(), parent instanceof MidnightConfigScreen));
        }
    }

    private UiButton addPreviewButton(UiToolbar toolbar, String key, PreviewItem item) {
        ItemStack icon = item.icon().isEmpty() ? new ItemStack(Items.BARRIER) : item.icon();
        UiButton button = toolbar.square(Side.LEFT, key, Component.empty(), () -> edit(() -> preview.show(item)));
        button.withItem(icon).setSelected(preview.isShown(item));
        return button;
    }

    /** The prices can still be downloading when the editor opens. */
    private void updateHeldButton() {
        heldButton.active = preview.canShowHeld();
        setTip(heldButton, heldButton.active ? "example.held" : "example.held.none");
    }

    @Override
    protected UiHistory<?> history() {
        return session.history();
    }

    @Override
    protected boolean hasUnsavedChanges() {
        return session.history().isDirty();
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
        saveButton.setEmphasized(session.history().isDirty());
        if (heldButton.active != preview.canShowHeld()) {
            updateHeldButton();
        }
        boolean canHover = !isPopupOpen() && preview.isOver(mouseX, mouseY);
        preview.render(graphics, font, mouseX, mouseY, canHover, heldKeys());
    }

    /** None while they may be for typing or for going back with Tab. */
    private HeldKeys heldKeys() {
        AbstractWidget focused = focusedWidget();
        boolean inUse = focused instanceof EditBox || focused != null && minecraft.getLastInputType().isKeyboard();
        return inUse || isPopupOpen() ? HeldKeys.NONE : HeldKeys.current(minecraft);
    }

    // ── Lines ──────────────────────────────────────────────────────────────────

    void openLine(PriceLine line) {
        session.select(line);
        preview.switchToShow(line);
        refresh();
    }

    void closeLine() {
        session.select(null);
        refresh();
    }

    // ── Input ──────────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !preview.isOver(event.x(), event.y())) {
            return false;
        }
        PriceLine line = preview.lineAt(event.x(), event.y());
        if (line != null && line != session.selected()) {
            HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.0f);
            openLine(line);
        } else if (line == null && session.selected() != null) {
            closeLine();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!isPopupOpen() && preview.isOver(mouseX, mouseY)) {
            preview.scroll(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** The settings of one line close before the editor does. */
    @Override
    protected Runnable closeInner() {
        PriceLine line = session.selected();
        if (line == null) {
            return null;
        }
        closeLine();
        return () -> openLine(line);
    }

    // ── Closing ────────────────────────────────────────────────────────────────

    @Override
    protected void leave() {
        PriceTooltip.onEditorClosedWithoutSaving();
        super.leave();
    }

    private void saveAndClose() {
        PriceStyle saved = session.style();
        store.save(saved);
        PriceTooltip.onStyleSaved(saved);
        SkyblockEnhancementsConfig.turnOnPriceTooltips(parent instanceof MidnightConfigScreen);
        HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.2f);
        super.leave();
    }

    static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.price_editor." + key, args);
    }
}
