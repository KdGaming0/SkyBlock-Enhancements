package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ScreenScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.ui.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.UiListRow;
import com.github.kd_gaming1.skyblockenhancements.ui.UiScrollArea;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTextField;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Sidebar of {@link ButtonEditorScreen} while no button is selected: the preset's name, a list of its
 * buttons, and changes to all of them at once.
 */
final class PresetPanel {

    private final ButtonEditorScreen screen;
    private final ButtonEditorSession session;

    /** Button ids by their row in the list. */
    private final Map<UiListRow, String> rows = new LinkedHashMap<>();

    private UiTextField nameField;

    PresetPanel(ButtonEditorScreen screen, ButtonEditorSession session) {
        this.screen = screen;
        this.session = session;
    }

    void clear() {
        rows.clear();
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
        clear();
        Preset active = session.activePreset();
        if (active == null) {
            return;
        }
        SidebarBuilder builder = new SidebarBuilder(screen, area);
        addPreset(builder, active);
        addButtonList(builder, active);
        addDefaults(builder, active);
        builder.finish();
    }

    private void addPreset(SidebarBuilder builder, Preset active) {
        builder.beginCard(text("section.preset"), text("button_count", active.buttons().size()));
        nameField = builder.field(
                text("preset_name"),
                builder.x,
                builder.w,
                text("preset_name"),
                32,
                active.name(),
                "preset_name",
                value -> {
                    session.renameActivePreset(value);
                    nameField.setInvalid(value.isBlank());
                });
        builder.nextRow();
        ShowInControls.add(
                builder, screen, text("scope"), "preset_scope", active.showIn(), session::setPresetShowIn, null);
        addPresetActions(builder);
        builder.endCard();
    }

    private void addPresetActions(SidebarBuilder builder) {
        int w = (builder.w - 2) / 2;
        builder.button(Variant.NEUTRAL, text("duplicate"), builder.x, w, "preset_action.duplicate", () -> screen.edit(
                () -> session.duplicateActivePreset(
                        text("preset_copy", session.activePreset().name()).getString())));
        builder.button(Variant.DANGER, text("delete"), builder.x + w + 2, w, "preset_action.delete",
                        () -> screen.edit(session::deleteActivePreset))
                .active = session.data().presets().size() > 1;
        builder.nextRow();
    }

    private void addButtonList(SidebarBuilder builder, Preset active) {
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

    private void addRows(SidebarBuilder builder, List<ShortcutButton> buttons) {
        for (ShortcutButton button : buttons) {
            Component name = button.label().isBlank() ? text("unnamed") : Component.literal(button.label());
            UiListRow row = builder.add(new UiListRow(
                    ButtonEditorScreen.THEME,
                    builder.x,
                    builder.y,
                    builder.w,
                    ButtonIcons.getItemStack(button.icon()),
                    name,
                    info(button),
                    () -> screen.selectFromList(button.id())));
            rows.put(row, button.id());
            builder.y += UiTheme.SLOT_SIZE + 1;
        }
        builder.y += UiTheme.GAP - 1;
    }

    /** The edge of a docked button, and whether it is hidden in some menus. */
    private static Component info(ShortcutButton button) {
        boolean everywhere = button.scope() == ScreenScope.ALL_CONTAINERS;
        String key = "scope_info." + (button.scope().usesMenus() ? "some_menus" : "inventory");
        if (!(button.placement() instanceof Docked docked)) {
            return everywhere ? Component.empty() : text(key);
        }
        Component edge = ButtonInspector.enumLabel("edge", docked.edge());
        return everywhere ? edge : text(key + "_edge", edge);
    }

    /** The look and menus of new buttons, and of all others without their own. */
    private void addDefaults(SidebarBuilder builder, Preset active) {
        long custom = active.buttons().stream().filter(active::isCustom).count();
        builder.beginCard(
                text("section.defaults"), custom > 0 ? text("custom_count", custom) : Component.empty());
        builder.label(text("style"), StyleSwatchPicker.HEIGHT);
        builder.add(new StyleSwatchPicker(
                ButtonEditorScreen.THEME,
                builder.controlX(),
                builder.y,
                text("style"),
                active.defaultStyle(),
                active.defaultColor(),
                ItemStack.EMPTY,
                style -> screen.edit(() -> session.setDefaultStyle(style))));
        builder.nextRow(StyleSwatchPicker.HEIGHT);
        if (active.defaultStyle() == ButtonStyle.COLOR) {
            builder.label(text("color"));
            builder.color(active.defaultColor(), session::previewDefaultColor);
            builder.nextRow();
        }

        builder.label(text("size"));
        builder.stepper(
                text("size"),
                builder.controlX(),
                active.defaultSize(),
                ButtonModel.MIN_BUTTON_SIZE,
                ButtonModel.MAX_BUTTON_SIZE,
                2,
                "default_size",
                value -> screen.edit(() -> session.setDefaultSize(value)));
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
