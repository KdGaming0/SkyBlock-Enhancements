package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.editor;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotSetup;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.github.kdgaming0.enhancedui.UiDraw;
import com.github.kdgaming0.enhancedui.UiHistory;
import com.github.kdgaming0.enhancedui.UiScreen;
import com.github.kdgaming0.enhancedui.UiTexts;
import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.dialog.UiConfirm;
import com.github.kdgaming0.enhancedui.layout.UiScrollArea;
import com.github.kdgaming0.enhancedui.layout.UiSidebar;
import com.github.kdgaming0.enhancedui.layout.UiToolbar.Side;
import com.github.kdgaming0.enhancedui.layout.UiToolbar;
import com.github.kdgaming0.enhancedui.widget.UiButton.Variant;
import com.github.kdgaming0.enhancedui.widget.UiButton;
import eu.midnightdust.lib.config.MidnightConfigScreen;
import java.util.function.Predicate;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Editor for slot layouts: which slots are locked and bound in each, and how that looks. The unsaved changes are in
 * {@link SlotEditorSession}, the inventory is {@link SlotPreview}, and {@link SlotEditorPanels} fills the sidebar.
 */
public final class SlotEditorScreen extends UiScreen implements SlotPreview.Listener {

    private static final UiTheme THEME = new UiTheme(() -> SkyblockEnhancementsConfig.menuTheme);

    private static final int GROUP_GAP = 6;
    private static final int SIDEBAR_W = UiSidebar.DEFAULT_W;
    /** Cancel and Save are not made smaller than this to keep the button for the theme. */
    private static final int MIN_ACTION_W = 60;
    private static final int MAX_ACTION_W = 104;
    private static final int THEME_W = UiTheme.LARGE_CONTROL_H + 1 + GROUP_GAP;
    /** Undo and Redo with the space around them, and what is between Cancel and Save. */
    private static final int HISTORY_W = 2 * (UiTheme.LARGE_CONTROL_H + 1 + GROUP_GAP + 2);
    private static final int STATUS_H = 16;

    private final SlotEditorSession session;
    private final SlotEditorPanels panels;
    private final Predicate<SlotSetup> onSave;

    private SlotPreview preview;
    private UiButton saveButton;
    /** Where the preview and the hint below it are. */
    private int previewAreaW;
    private boolean showStatus;

    /** {@code onSave} gets the changed setup right before this closes. If it returns false, this stays open. */
    public SlotEditorScreen(Screen parent, SlotSetup setup, Predicate<SlotSetup> onSave) {
        super(THEME, text("title"), parent);
        this.session = new SlotEditorSession(setup, number -> text("new_name", number).getString());
        this.panels = new SlotEditorPanels(this, session);
        this.onSave = onSave;
    }

    // ── Widgets ────────────────────────────────────────────────────────────────

    @Override
    protected void build() {
        buildToolbar();
        int sidebarX = width - SIDEBAR_W;
        int sidebarY = UiToolbar.HEIGHT;
        int spaceH = height - UiToolbar.HEIGHT;
        boolean compact = sidebarX < SlotPreview.W + 2 * UiTheme.GAP;
        if (compact) { // The preview goes above the sidebar, and only has the slots that are needed most.
            previewAreaW = width;
            showStatus = false;
            sidebarX = (width - SIDEBAR_W) / 2;
            sidebarY += SlotPreview.SHORT_H + UiTheme.GAP;
        } else {
            previewAreaW = sidebarX;
            showStatus = spaceH >= SlotPreview.H + 2 * STATUS_H;
        }
        int previewH = compact ? SlotPreview.SHORT_H : SlotPreview.H;
        int previewY = compact ? UiToolbar.HEIGHT : UiToolbar.HEIGHT + (spaceH - previewH) / 2;
        preview = add("preview", new SlotPreview(
                THEME, (previewAreaW - SlotPreview.W) / 2, previewY, compact, text("preview"), session, this));

        UiScrollArea sidebar =
                new UiScrollArea(THEME, sidebarX, sidebarY, SIDEBAR_W, height - sidebarY, text("sidebar"));
        panels.build(sidebar);
        addArea(session.isMakingLayout() ? "new" : "layout", sidebar);
    }

    private void buildToolbar() {
        UiToolbar toolbar = new UiToolbar(this);
        int space = toolbar.space() - HISTORY_W;
        boolean showTheme = space - THEME_W >= 2 * MIN_ACTION_W; // It can also be changed in the config.
        int actionW = Math.min(MAX_ACTION_W, (showTheme ? space - THEME_W : space) / 2);
        saveButton = toolbar.button(Side.RIGHT, "save", Variant.PRIMARY, UiTexts.SAVE, actionW, this::saveAndClose);
        saveButton.setSilent(); // Plays its own sound.
        saveButton.activeWhen(() -> !session.isMakingLayout()); // It would be left out.
        toolbar.button(Side.RIGHT, "cancel", Variant.NEUTRAL, CommonComponents.GUI_CANCEL, actionW, this::onClose);
        toolbar.gap(Side.RIGHT);
        toolbar.history(Side.RIGHT);
        if (showTheme) {
            toolbar.gap(Side.RIGHT);
            toolbar.theme(Side.RIGHT, () -> SkyblockEnhancementsConfig.setMenuTheme(
                    THEME.mode().next(), parent instanceof MidnightConfigScreen));
        }
    }

    @Override
    public Component tip(String key) {
        return key.equals("cancel") ? null : text("tip." + key);
    }

    @Override
    protected UiHistory<?> history() {
        return session.history();
    }

    @Override
    protected boolean hasUnsavedChanges() {
        return session.hasUnsavedChanges();
    }

    // ── Rendering ──────────────────────────────────────────────────────────────

    @Override
    protected void renderBehind(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        saveButton.setEmphasized(session.history().isDirty());
        preview.highlight(isPopupOpen() ? -1 : panels.markedBind());
        if (showStatus) {
            int w = previewAreaW - 2 * UiTheme.GAP;
            UiDraw.centeredText(graphics, font, status(w), UiTheme.GAP, height - STATUS_H, w,
                    STATUS_H, UiTheme.ON_DARK.textMuted());
        }
    }

    @Override
    public void tick() {
        super.tick();
        panels.tick();
    }

    String clipboard() {
        return minecraft.keyboardHandler.getClipboard();
    }

    void setClipboard(String text) {
        minecraft.keyboardHandler.setClipboard(text);
    }

    private Component status(int maxWidth) {
        if (session.isMakingLayout()) {
            return text("status.new");
        }
        if (!preview.isDragging()) {
            Component all = text("status");
            return font.width(all) <= maxWidth ? all : text("status.short");
        }
        int hotbar = preview.hotbarSlotToBind();
        return hotbar >= 0 ? text("status.release", hotbar + 1) : text("status.drag");
    }

    // ── Slots ──────────────────────────────────────────────────────────────────

    @Override
    public void onLock(int slot) {
        edit(() -> playClick(session.toggleLock(slot)));
    }

    @Override
    public void onBind(int slot, int other) {
        edit(() -> {
            if (session.bind(slot, other)) {
                playClick(true);
            }
        });
    }

    @Override
    public void onUnbind(int slot) {
        edit(() -> {
            if (session.unbind(slot)) {
                playClick(false);
            }
        });
    }

    private void playClick(boolean positive) {
        if (session.setup().look().sounds()) {
            HudFeedback.playClick(positive);
        }
    }

    // ── Layouts ────────────────────────────────────────────────────────────────

    void openNewLayout() {
        edit(session::startDraft);
        if (controls().find(SlotEditorPanels.NEW_NAME) instanceof EditBox field) {
            focus(field);
        }
    }

    void closeNewLayout() {
        edit(session::discardDraft);
    }

    void createLayout() {
        edit(session::createDraft);
    }

    /** Asks first, since a layout can be a lot of work and Undo is gone after saving. */
    void deleteLayout() {
        minecraft.gui.setScreen(UiConfirm.danger(
                THEME,
                this,
                text("delete_title", session.setup().selected().name()),
                text("delete_message"),
                UiTexts.DELETE,
                () -> edit(() -> session.edit(SlotSetup::withoutSelected))));
    }

    /** A new layout closes before the editor does. */
    @Override
    protected Runnable closeInner() {
        if (!session.isMakingLayout()) {
            return null;
        }
        closeNewLayout();
        return this::openNewLayout;
    }

    // ── Input ──────────────────────────────────────────────────────────────────

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape() && session.isMakingLayout() && !isPopupOpen()) {
            closeNewLayout();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected void endTyping(KeyEvent event) {
        if (session.isMakingLayout()) {
            createLayout(); // Esc never gets here then.
        } else {
            super.endTyping(event);
            refresh(); // Shows the new name in the list of layouts too.
        }
    }

    @Override
    protected void onHistoryMoved() {
        session.onHistoryMoved(); // Undo is about the layout behind a new one.
    }

    // ── Closing ────────────────────────────────────────────────────────────────

    private void saveAndClose() {
        if (!onSave.test(session.finished())) {
            HudFeedback.playClick(false);
            return;
        }
        HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.2f);
        leave();
    }

    static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.slot_editor." + key, args);
    }
}
