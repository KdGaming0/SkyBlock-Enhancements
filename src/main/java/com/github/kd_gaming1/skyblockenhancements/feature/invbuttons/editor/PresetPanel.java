package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ButtonIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CustomImageIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IslandScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ScreenScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.InventoryButtonsMod;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiScrollArea;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiSidebar;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiPopupMenu.Item;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiListRow;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiTextField;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;

/**
 * Sidebar of {@link ButtonEditorScreen} while no button is selected: which preset is edited, its settings,
 * a list of its buttons, and changes to all of them at once.
 */
final class PresetPanel {

    private static final int EXPORTED_TICKS = 30;

    private final ButtonEditorScreen screen;
    private final ButtonEditorSession session;
    private final List<InventoryButtonsMod.Layout> otherLayouts =
            new InventoryButtonsMod(FabricLoader.getInstance().getConfigDir()).layouts();

    /** Button ids by their row in the list. */
    private final Map<UiListRow, String> rows = new LinkedHashMap<>();

    private UiTextField nameField;
    private UiButton exportButton;
    /** How long the export button still says that it worked. */
    private int exportedTicks;

    PresetPanel(ButtonEditorScreen screen, ButtonEditorSession session) {
        this.screen = screen;
        this.session = session;
    }

    void clear() {
        rows.clear();
        exportButton = null;
        exportedTicks = 0;
    }

    void tick() {
        if (exportedTicks > 0 && --exportedTicks == 0) {
            exportButton.setMessage(text("export"));
        }
    }

    /** The button whose list entry is under the mouse, or null. */
    String hoveredButtonId() {
        for (Map.Entry<UiListRow, String> row : rows.entrySet()) {
            if (row.getKey().isHovered()) {
                return row.getValue();
            }
        }
        return null;
    }

    void build(UiScrollArea area) {
        Preset active = session.activePreset();
        UiSidebar builder = new UiSidebar(screen, area);
        if (InventoryButtons.getStore().isReadOnly()) {
            builder.beginCard(text("section.not_saved"), Component.empty());
            builder.paragraph(text("not_saved"));
            builder.endCard();
        }
        addPreset(builder, active);
        addButtonList(builder, active);
        addDefaults(builder, active);
        builder.finish();
    }

    private void addPreset(UiSidebar builder, Preset active) {
        builder.beginCard(text("section.preset"), text("button_count", active.buttons().size()));
        UiButton[] picker = new UiButton[1];
        picker[0] = builder.button(
                        Variant.NEUTRAL, Component.literal(active.name()), builder.x, builder.w, "preset_menu",
                        () -> screen.openPopup(picker[0], presetItems()))
                .asDropdown();
        builder.nextRow();
        addNewPresetActions(builder);
        builder.divider();

        builder.label(text("name"));
        nameField = builder.field(
                text("preset_name"),
                builder.controlX(),
                builder.controlW(),
                text("preset_name"),
                Math.max(ButtonModel.MAX_PRESET_NAME, active.name().length()), // Older ones can be longer.
                active.name(),
                "preset_name",
                value -> {
                    session.renameActivePreset(value);
                    nameField.setInvalid(value.isBlank());
                    picker[0].setMessage(Component.literal(session.activePreset().name()));
                });
        builder.nextRow();
        ShowInControls.add(
                builder, screen, text("preset_scope"), "preset_scope", active.showIn(), session::setPresetShowIn, null);
        IslandControls.addForPreset(builder, screen, session);
        addPresetActions(builder, active);
        builder.endCard();
    }

    private List<Item> presetItems() {
        Preset active = session.activePreset();
        return session.data().presets().stream()
                .map(preset -> Item.option(
                        Component.literal(preset.name()), preset == active, () -> screen.showPreset(preset.id())))
                .toList();
    }

    /** The two ways to get another preset. */
    private void addNewPresetActions(UiSidebar builder) {
        int w = (builder.w - 2) / 2;
        builder.button(Variant.NEUTRAL, text("preset_new"), builder.x, w, "preset_new", screen::openNewPreset);
        UiButton[] importButton = new UiButton[1];
        importButton[0] = builder.button(
                Variant.NEUTRAL, text("import"), builder.x + w + 2, w, "preset_action.import",
                () -> openImport(importButton[0]));
        builder.nextRow();
    }

    /** What can be done with this preset. */
    private void addPresetActions(UiSidebar builder, Preset active) {
        int w = (builder.w - 4) / 3;
        int deleteX = builder.x + builder.w - w;
        builder.button(Variant.NEUTRAL, text("duplicate"), builder.x, w, "preset_action.duplicate", () -> screen.edit(
                () -> session.duplicateActivePreset(
                        text("preset_copy", session.activePreset().name()).getString())));
        exportButton = builder.button(
                Variant.NEUTRAL, text("export"), builder.x + w + 2, w, "preset_action.export", () -> {
                    screen.exportPreset();
                    exportButton.setMessage(text("exported"));
                    exportedTicks = EXPORTED_TICKS;
                });
        exportButton.active = !active.buttons().isEmpty();
        builder.button(Variant.DANGER, text("delete"), deleteX, w, "preset_action.delete", screen::deletePreset)
                .active = session.data().presets().size() > 1;
        builder.nextRow();
        if (active.buttons().stream().anyMatch(button -> button.icon() instanceof CustomImageIcon)) {
            builder.paragraph(text("export_without_pictures"));
        }
    }

    /** Asks where from if there are files of Inventory Buttons. */
    private void openImport(UiButton anchor) {
        if (otherLayouts.isEmpty()) {
            screen.openImport(null);
            return;
        }
        screen.openActions(anchor, List.of(
                Item.action(text("import_clipboard"), () -> screen.openImport(null)),
                Item.submenu(text("import_mod"), layoutItems())));
    }

    /** What that mod shows now, and the profiles saved in it. */
    private List<Item> layoutItems() {
        List<Item> items = new ArrayList<>();
        boolean afterCurrent = false;
        for (InventoryButtonsMod.Layout layout : otherLayouts) {
            Component name = layout.isCurrent() ? text("import_mod.current") : Component.literal(layout.name());
            Item item = Item.action(name, () -> screen.openImport(layout));
            items.add(afterCurrent ? item.withDivider() : item);
            afterCurrent = layout.isCurrent();
        }
        return items;
    }

    private void addButtonList(UiSidebar builder, Preset active) {
        int top = builder.y;
        builder.beginCard(text("section.buttons"), Component.empty());
        int listTop = builder.y + 3;
        builder.y = top + 2;
        builder.button(Variant.NEUTRAL, Component.literal("+"), builder.x + builder.w - 16, 16, "add_button",
                screen::addButtonNearSelected);
        builder.y = listTop;

        List<ShortcutButton> docked = Arrays.stream(DockEdge.values())
                .flatMap(edge -> ButtonLayout.dockRows(active.buttons(), edge).stream())
                .flatMap(List::stream)
                .toList();
        List<ShortcutButton> free = active.buttons().stream()
                .filter(button -> button.placement() instanceof Anchored)
                .toList();
        if (active.buttons().isEmpty()) {
            builder.paragraph(text("help_empty"));
        }
        if (!docked.isEmpty()) {
            builder.group(text("mode_docked"), text("group.docked"));
            addRows(builder, docked);
        }
        if (!docked.isEmpty() && !free.isEmpty()) {
            builder.divider();
        }
        if (!free.isEmpty()) {
            builder.group(text("mode_free"), text("group.free"));
            addRows(builder, free);
        }
        builder.endCard();
    }

    private void addRows(UiSidebar builder, List<ShortcutButton> buttons) {
        for (ShortcutButton button : buttons) {
            Component name = button.label().isBlank() ? unnamed(button) : Component.literal(button.label());
            UiListRow row = builder.add("button", new UiListRow(
                    ButtonEditorScreen.THEME,
                    builder.x,
                    builder.y,
                    builder.w,
                    ButtonIcons.graphic(button.icon()),
                    name,
                    info(button),
                    () -> screen.selectFromList(button.id())));
            rows.put(row, button.id());
            builder.y += UiTheme.SLOT_SIZE + 1;
        }
        builder.y += UiTheme.GAP - 1;
    }

    /** What the button does, as imported buttons have no names. */
    private Component unnamed(ShortcutButton button) {
        List<Component> actions = ButtonRenderer.describeActions(button, session::presetDisplayName);
        return actions.isEmpty() ? text("unnamed") : actions.getFirst();
    }

    /** The edge of a docked button, and whether it is hidden in some menus or on some islands, or everywhere. */
    private Component info(ShortcutButton button) {
        ScreenScope menus = button.showIn().scope();
        boolean hidden =
                !session.isShownOnAnyIsland(button) || !session.activePreset().isShownInAnyMenu(button);
        boolean everywhere = !hidden
                && menus == ScreenScope.ALL_CONTAINERS
                && button.islands().scope() == IslandScope.ALL;
        String key = "scope_info.";
        if (hidden) {
            key += "hidden";
        } else if (menus == ScreenScope.ALL_CONTAINERS) {
            key += "some_islands";
        } else {
            key += menus.usesMenus() ? "some_menus" : "inventory";
        }
        if (!(button.placement() instanceof Docked docked)) {
            return everywhere ? Component.empty() : text(key);
        }
        Component edge = ButtonInspector.enumLabel("edge", docked.edge());
        return everywhere ? edge : text(key + "_edge", edge);
    }

    /** The look and menus of new buttons, and of all others without their own. */
    private void addDefaults(UiSidebar builder, Preset active) {
        long custom = active.buttons().stream().filter(active::isCustom).count();
        builder.beginCard(
                text("section.defaults"), custom > 0 ? text("custom_count", custom) : Component.empty());
        LookControls.add(
                builder,
                screen,
                active.defaultStyle(),
                active.defaultColor(),
                active.defaultSize(),
                null,
                "default_size",
                session::setDefaultStyle,
                session::previewDefaultColor,
                session::setDefaultSize);
        builder.nextRow();
        ShowInControls.add(
                builder, screen, text("scope"), "default_scope", active.defaultShowIn(), session::setDefaultShowIn, null);
        if (custom > 0) {
            builder.button(Variant.NEUTRAL, text("reset_custom"), builder.controlX(), builder.controlW(),
                    "reset_custom", () -> screen.edit(session::resetAllCustom));
            builder.nextRow();
        }
        builder.endCard();
    }

    private static Component text(String key, Object... args) {
        return ButtonEditorScreen.text(key, args);
    }
}
