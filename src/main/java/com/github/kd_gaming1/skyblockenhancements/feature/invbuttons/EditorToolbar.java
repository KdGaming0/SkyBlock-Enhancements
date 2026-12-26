package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.ui.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.UiPopupMenu;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.UiThemeMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Top row of {@link ButtonEditorScreen}: presets on the left, preview options in the middle, theme, Undo
 * and Redo beside the sidebar, and Cancel and Save above it.
 */
final class EditorToolbar {

    static final int HEIGHT = 28;

    private static final int BUTTON_Y = 6;
    private static final int SIZE = UiTheme.LARGE_CONTROL_H;
    private static final int MARGIN = 6;
    private static final int GAP = 1;
    private static final int GROUP_GAP = 6;
    private static final int ACTION_GAP = 2;
    private static final int MIN_PRESET_W = 60;
    private static final int MAX_PRESET_W = 128;
    private static final int PAIR_W = 2 * SIZE + GAP;
    /** Inventory, chest and grid; the side panels are left out when space is short. */
    private static final int MIN_PREVIEW_W = PAIR_W + GROUP_GAP + SIZE;
    /** Everything left of Cancel at its smallest, but without the theme button. */
    private static final int MIN_LEFT_W =
            MARGIN + MIN_PRESET_W + GAP + SIZE + GROUP_GAP + MIN_PREVIEW_W + GROUP_GAP + PAIR_W + MARGIN;
    private static final int[] GRID_STEPS = {0, 2, 4, 8, 9, 18};

    private final ButtonEditorScreen screen;
    private final ButtonEditorSession session;
    private final EditorCanvas canvas;

    private UiButton presetButton;
    private String lastPresetName;
    private UiButton gridButton;
    private UiButton undoButton;
    private UiButton redoButton;
    private UiButton saveButton;

    EditorToolbar(ButtonEditorScreen screen, ButtonEditorSession session, EditorCanvas canvas) {
        this.screen = screen;
        this.session = session;
        this.canvas = canvas;
    }

    void updateButtons() {
        // Nothing else can be changed or saved until the new preset is made or cancelled.
        boolean editing = !screen.isMakingPreset();
        undoButton.active = editing && session.canUndo();
        redoButton.active = editing && session.canRedo();
        saveButton.active = editing;
        saveButton.setEmphasized(session.isDirty());
        String name = session.activePreset().name();
        if (!name.equals(lastPresetName)) {
            lastPresetName = name;
            presetButton.setMessage(Component.literal(name)); // The name can be edited in the sidebar.
        }
    }

    void build(int sidebarX) {
        lastPresetName = session.activePreset().name();
        // Cancel and Save fill the space above the sidebar, but shrink when the rest needs some of it.
        int right = sidebarX + SidebarBuilder.CARD_W;
        int themeW = GROUP_GAP + SIZE;
        int actionW = actionWidth(right - MIN_LEFT_W - themeW);
        boolean showTheme = right - actionsWidth(actionW) >= MIN_LEFT_W + themeW;
        if (!showTheme) {
            actionW = actionWidth(right - MIN_LEFT_W); // The theme can also be changed in the config.
        }
        int actionsX = right - actionsWidth(actionW);
        addCancelAndSave(actionsX, actionW);
        int undoX = actionsX - MARGIN - PAIR_W;
        addHistory(undoX);
        int rightX = undoX; // Where the space for the presets and preview options ends.
        if (showTheme) {
            rightX -= themeW;
            addThemeButton(rightX);
        }

        int previewW = MIN_PREVIEW_W + PAIR_W + GROUP_GAP;
        int room = rightX - MARGIN - 2 * GROUP_GAP - previewW - GAP - SIZE;
        boolean sidePanels = room >= MIN_PRESET_W;
        if (!sidePanels) {
            previewW = MIN_PREVIEW_W;
            room = rightX - MARGIN - 2 * GROUP_GAP - previewW - GAP - SIZE;
        }
        int presetW = Math.clamp(room, SIZE, MAX_PRESET_W);
        presetButton = addButton(
                        "preset_menu",
                        Variant.NEUTRAL,
                        presetName(),
                        MARGIN,
                        presetW,
                        () -> screen.openPopup(presetButton, presetMenuItems()))
                .asDropdown();
        ButtonEditorScreen.setTip(presetButton, "preset_menu");

        int newX = MARGIN + presetW + GAP;
        UiButton newPreset =
                addButton("preset_new", Variant.NEUTRAL, Component.literal("+"), newX, SIZE, screen::openNewPreset);
        newPreset.setSelected(screen.isMakingPreset());
        ButtonEditorScreen.setTip(newPreset, "preset_new");

        int presetEnd = newX + SIZE;
        addPreviewOptions(presetEnd + Math.max(GROUP_GAP, (rightX - presetEnd - previewW) / 2), sidePanels);
    }

    /** How wide Cancel and Save can each be with this much space for both, but never too small for their text. */
    private int actionWidth(int space) {
        Font font = screen.getFont();
        int min = Math.max(font.width(CommonComponents.GUI_CANCEL), font.width(text("save"))) + 10;
        int max = (SidebarBuilder.CARD_W - ACTION_GAP) / 2;
        return Math.clamp((space - ACTION_GAP) / 2, Math.min(min, max), max);
    }

    private static int actionsWidth(int actionW) {
        return 2 * actionW + ACTION_GAP;
    }

    private void addCancelAndSave(int x, int w) {
        addButton("cancel", Variant.NEUTRAL, CommonComponents.GUI_CANCEL, x, w, screen::onClose);
        saveButton = addButton("save", Variant.PRIMARY, text("save"), x + w + ACTION_GAP, w, screen::saveAndClose);
        saveButton.setSilent(); // These three play their own sounds.
    }

    private void addThemeButton(int x) {
        UiThemeMode mode = ButtonEditorScreen.THEME.mode();
        UiButton button = addButton("theme", Variant.NEUTRAL, text("theme"), x, SIZE, screen::switchTheme)
                .withPicture(ButtonEditorScreen.THEME.modeIcon());
        ButtonEditorScreen.setTip(button, "theme." + mode.name().toLowerCase(Locale.ROOT));
    }

    private void addHistory(int x) {
        undoButton = addButton("undo", Variant.NEUTRAL, text("undo"), x, SIZE, screen::performUndo)
                .withIcon(ButtonEditorScreen.THEME.icon("undo"));
        redoButton = addButton("redo", Variant.NEUTRAL, text("redo"), x + SIZE + GAP, SIZE, screen::performRedo)
                .withIcon(ButtonEditorScreen.THEME.icon("redo"));
        ButtonEditorScreen.setTip(undoButton, "undo");
        ButtonEditorScreen.setTip(redoButton, "redo");
        undoButton.setSilent();
        redoButton.setSilent();
    }

    private void addPreviewOptions(int startX, boolean sidePanels) {
        int x = startX;
        addToggle("preview.inventory", Items.ARMOR_STAND, x, canvas.canPreview(true), !canvas.isChest(), () -> canvas.setChest(false));
        x += SIZE + GAP;
        addToggle("preview.chest", Items.CHEST, x, canvas.canPreview(false), canvas.isChest(), () -> canvas.setChest(true));
        x += SIZE + GROUP_GAP;

        if (sidePanels) {
            addToggle("preview.book", Items.KNOWLEDGE_BOOK, x, canvas.canShowRecipeBook(), canvas.showsRecipeBook(),
                    canvas::toggleRecipeBook);
            x += SIZE + GAP;
            addToggle("preview.effects", Items.POTION, x, canvas.canShowEffects(), canvas.showsEffects(),
                    canvas::toggleEffects);
            x += SIZE + GROUP_GAP;
        }

        // Shows the snap distance while on, and an icon while off.
        int step = canvas.gridStep();
        gridButton = addButton(
                "grid",
                Variant.NEUTRAL,
                Component.literal(String.valueOf(step)),
                x,
                SIZE,
                () -> screen.openPopup(gridButton, gridMenuItems()));
        if (step == 0) {
            gridButton.withIcon(ButtonEditorScreen.THEME.icon("grid"));
        }
        gridButton.setSelected(step != 0 || canvas.isAligning());
        ButtonEditorScreen.setTip(gridButton, "grid");
    }

    private void addToggle(String key, Item item, int x, boolean enabled, boolean on, Runnable toggle) {
        UiButton button = addButton(key, Variant.NEUTRAL, Component.empty(), x, SIZE, () -> screen.edit(toggle))
                .withItem(new ItemStack(item));
        button.active = enabled;
        button.setSelected(on);
        ButtonEditorScreen.setTip(button, key);
    }

    private List<UiPopupMenu.Item> gridMenuItems() {
        List<UiPopupMenu.Item> items = new ArrayList<>();
        for (int step : GRID_STEPS) {
            Component name = switch (step) {
                case 0 -> text("grid.off");
                case 9 -> text("grid.half_slot", step);
                case 18 -> text("grid.slot", step);
                default -> text("grid.pixels", step);
            };
            items.add(UiPopupMenu.Item.option(
                    name, step == canvas.gridStep(), () -> screen.edit(() -> canvas.setGridStep(step))));
        }
        items.add(UiPopupMenu.Item.option(text("grid.align"), canvas.isAligning(), () -> screen.edit(canvas::toggleAligning))
                .withDivider());
        return items;
    }

    // ── Presets ────────────────────────────────────────────────────────────────

    private Component presetName() {
        return Component.literal(session.activePreset().name());
    }

    private List<UiPopupMenu.Item> presetMenuItems() {
        List<UiPopupMenu.Item> items = new ArrayList<>();
        Preset active = session.activePreset();
        List<Preset> presets = session.data().presets();
        for (Preset preset : presets) {
            items.add(UiPopupMenu.Item.option(
                    Component.literal(preset.name()), preset == active, () -> screen.showPreset(preset.id())));
        }
        return items;
    }

    /** {@code key} lets the button keep the keyboard focus when the toolbar is rebuilt. */
    private UiButton addButton(String key, Variant variant, Component text, int x, int w, Runnable onPress) {
        UiButton button = screen.add(new UiButton(
                ButtonEditorScreen.THEME, variant, x, BUTTON_Y, w, SIZE, text, onPress));
        screen.controls().add(key, button);
        return button;
    }

    private static Component text(String key, Object... args) {
        return ButtonEditorScreen.text(key, args);
    }
}
