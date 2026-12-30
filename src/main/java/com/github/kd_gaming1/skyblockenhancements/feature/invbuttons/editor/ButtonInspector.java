package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonActions;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonActions.PlaceholderContext;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonScreens;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonSettings;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorSession.DockPosition;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ButtonIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ModIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchor;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CopyText;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.OpenScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.OpenUrl;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SwitchPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SwitchSlotLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ToggleSetting;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.UnknownAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker.ChoicePickerScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLayoutList;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotManager;
import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.layout.UiScrollArea;
import com.github.kdgaming0.enhancedui.layout.UiSidebar;
import com.github.kdgaming0.enhancedui.popup.UiPopupMenu.Item;
import com.github.kdgaming0.enhancedui.widget.UiButton;
import com.github.kdgaming0.enhancedui.widget.UiButton.Variant;
import com.github.kdgaming0.enhancedui.widget.UiSegmentedControl.Segment;
import com.github.kdgaming0.enhancedui.widget.UiStepper;
import com.github.kdgaming0.enhancedui.widget.UiTextField;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/**
 * Sidebar of {@link ButtonEditorScreen} for the selected button. Each {@code add...} method builds one
 * section, ordered by how often it is used.
 */
final class ButtonInspector {

    private enum ActionKind {
        NONE,
        RUN_COMMAND,
        COPY_TEXT,
        OPEN_URL,
        SWITCH_PRESET,
        SWITCH_SLOT_LAYOUT,
        OPEN_SCREEN,
        TOGGLE_SETTING
    }

    /** The game cuts off longer chat messages. */
    private static final int MAX_CHAT_LENGTH = 256;
    /** For links and copied text. */
    private static final int MAX_TEXT_LENGTH = 8192;

    private final ButtonEditorScreen screen;
    private final ButtonEditorSession session;
    /** What each click used to do, so switching its action type and back does not lose typed text. */
    private final Map<String, ButtonAction> replacedActions = new HashMap<>();

    private ClickTrigger activeTrigger = ClickTrigger.LEFT;

    /** The corner shown as selected, or null while the controls are for a docked button. */
    private Anchor shownAnchor;
    private UiTextField offsetXField;
    private UiTextField offsetYField;
    private boolean suppressResponders;

    ButtonInspector(ButtonEditorScreen screen, ButtonEditorSession session) {
        this.screen = screen;
        this.session = session;
    }

    void resetTrigger() {
        activeTrigger = ClickTrigger.LEFT;
    }

    void clear() {
        offsetXField = null;
        offsetYField = null;
    }

    void build(UiScrollArea area, ShortcutButton selected) {
        UiSidebar builder = new UiSidebar(screen, area);
        addIdentity(builder, selected);
        addClickAction(builder, selected);
        addAppearance(builder, selected);
        addShowIn(builder, selected);
        addPlacement(builder, selected);
        builder.finish();
    }

    // ── Sections ───────────────────────────────────────────────────────────────

    private void addIdentity(UiSidebar builder, ShortcutButton selected) {
        builder.beginCard();
        Component presetName = Component.literal(session.activePreset().name());
        int backW = Math.min(builder.w, UiButton.widthWithIcon(screen.getFont(), presetName));
        builder.button(Variant.NEUTRAL, presetName, builder.x, backW, "back_to_preset", screen::openPresetPanel)
                .withIconAndText(ButtonEditorScreen.THEME.icon("back"));
        builder.nextRow();

        int rowY = builder.y;
        int slotX = builder.x;
        UiButton icon = builder.add("pick_icon", new UiButton(
                        ButtonEditorScreen.THEME,
                        Variant.SLOT,
                        slotX,
                        rowY,
                        UiTheme.SLOT_SIZE,
                        UiTheme.SLOT_SIZE,
                        Component.empty(),
                        screen::openIconPicker)
                .withItem(ButtonIcons.graphic(selected.icon())));
        icon.setTooltip(Tooltip.create(screen.tip("pick_icon")));

        builder.y = rowY + 1;
        int size = UiSidebar.CONTROL_H;
        int deleteX = builder.x + builder.w - size;
        int duplicateX = deleteX - 1 - size;
        builder.iconButton(Variant.NEUTRAL, "copy", text("duplicate"), duplicateX, "duplicate",
                screen::duplicateSelected);
        builder.iconButton(Variant.DANGER, "trash", text("delete"), deleteX, "delete", screen::deleteSelected);

        int fieldX = slotX + UiTheme.SLOT_SIZE + UiTheme.GAP;
        builder.field(
                text("label"),
                fieldX,
                duplicateX - UiTheme.GAP - fieldX,
                text("label_hint"),
                48,
                selected.label(),
                "label",
                value -> session.editSelected("label:" + selected.id(), button -> button.withLabel(value)));
        builder.y = rowY;
        builder.nextRow(UiTheme.SLOT_SIZE);
        builder.endCard();
    }

    private void addClickAction(UiSidebar builder, ShortcutButton selected) {
        ClickTrigger[] triggers = ClickTrigger.values();
        builder.beginCard(
                text("section.click_action"), text("actions_set", selected.actions().size(), triggers.length));
        List<Segment> segments = Arrays.stream(triggers)
                .map(trigger -> new Segment(
                        enumLabel("trigger", trigger),
                        enumLabel("tip.trigger", trigger),
                        selected.actionFor(trigger) == null))
                .toList();
        builder.segments("trigger", text("section.click_action"), builder.x, builder.w, segments, activeTrigger.ordinal(),
                index -> {
                    activeTrigger = triggers[index];
                    session.endTypingRun();
                });
        builder.nextRow();

        ButtonAction action = selected.actionFor(activeTrigger);
        ActionKind kind = kindOf(action);
        Component name = action instanceof UnknownAction(var type, _)
                ? text("action_unsupported", type)
                : enumLabel("action", kind);
        builder.label(text("action_type"));
        builder.dropdown(name, "action", () -> Arrays.stream(ActionKind.values())
                .map(option -> choice(
                        enumLabel("action", option),
                        option == kind && !(action instanceof UnknownAction),
                        () -> changeActionKind(option)))
                .toList());
        builder.nextRow();
        addActionValue(builder, selected, action, kind);
        builder.endCard();
    }

    private void addActionValue(
            UiSidebar builder, ShortcutButton selected, ButtonAction action, ActionKind kind) {
        if (action == null || action instanceof UnknownAction) {
            return;
        }
        builder.label(enumLabel("value", kind));
        switch (action) {
            case RunCommand(var command) -> addTextValue(builder, selected, kind, "/warp hub", command);
            case CopyText(var value) ->
                    addTextValue(builder, selected, kind, "https://sky.shiiyu.moe/stats/{player}", value);
            case OpenUrl(var url) -> addTextValue(builder, selected, kind, "https://wiki.hypixel.net", url);
            case SwitchPreset(var presetId) -> builder.dropdown(
                    orMissing(presetName(presetId), "missing_preset"), "value.switch_preset",
                    () -> session.data().presets().stream()
                            .map(preset -> choice(
                                    Component.literal(preset.name()),
                                    preset.id().equals(presetId),
                                    () -> setAction(new SwitchPreset(preset.id()))))
                            .toList());
            case SwitchSlotLayout(var layoutId) -> builder.dropdown(
                    orMissing(slotLayoutName(layoutId), "missing_slot_layout"), "value.switch_slot_layout",
                    () -> slotLayoutItems(layoutId));
            case OpenScreen(var target) -> builder.picker(
                    orMissing(ButtonScreens.label(target), "missing_screen", target), "value.open_screen",
                    () -> openScreenPicker(target));
            case ToggleSetting(var id) -> {
                ButtonSettings.Setting setting = ButtonSettings.find(id);
                builder.picker(
                        orMissing(setting != null ? setting.name() : null, "missing_setting", id),
                        "value.toggle_setting",
                        () -> openSettingPicker(id));
            }
            case UnknownAction _ -> {}
        }
        builder.nextRow();
    }

    private Component presetName(String presetId) {
        String name = session.presetDisplayName(presetId);
        return name != null ? Component.literal(name) : null;
    }

    private static Component slotLayoutName(String layoutId) {
        if (SlotLayoutList.NEXT.equals(layoutId)) {
            return text("next_slot_layout");
        }
        String name = SlotManager.layoutName(layoutId);
        return name != null ? Component.literal(name) : null;
    }

    private List<Item> slotLayoutItems(String current) {
        List<Item> items = new ArrayList<>();
        for (SlotLayout layout : SlotManager.layouts()) {
            items.add(choice(
                    Component.literal(layout.name()),
                    layout.id().equals(current),
                    () -> setAction(new SwitchSlotLayout(layout.id()))));
        }
        items.add(choice(
                text("next_slot_layout"),
                SlotLayoutList.NEXT.equals(current),
                () -> setAction(new SwitchSlotLayout(SlotLayoutList.NEXT))).withDivider());
        return items;
    }

    private static Component orMissing(Component name, String key, Object... args) {
        return name != null ? name : ButtonRenderer.problem(key, args);
    }

    private void openScreenPicker(String target) {
        ModIcons icons = new ModIcons();
        Minecraft.getInstance().gui.setScreen(new ChoicePickerScreen(
                screen, "screens", ButtonScreens.choices(icons), target,
                picked -> setAction(new OpenScreen(picked)), icons::close));
    }

    private void openSettingPicker(String id) {
        Minecraft.getInstance().gui.setScreen(new ChoicePickerScreen(
                screen, "settings", ButtonSettings.choices(), id,
                picked -> setAction(new ToggleSetting(picked)), () -> {}));
    }

    private void addTextValue(
            UiSidebar builder, ShortcutButton selected, ActionKind kind, String placeholder, String value) {
        ClickTrigger trigger = activeTrigger;
        int placeholdersX = builder.controlX() + builder.controlW() - UiSidebar.CONTROL_H;
        UiTextField[] field = new UiTextField[1];
        field[0] = builder.field(
                text("action_value"),
                builder.controlX(),
                placeholdersX - 1 - builder.controlX(),
                Component.literal(placeholder),
                kind == ActionKind.RUN_COMMAND ? MAX_CHAT_LENGTH : MAX_TEXT_LENGTH,
                value,
                "value." + kind.name().toLowerCase(Locale.ROOT),
                updated -> {
                    session.editSelected(
                            "action:" + selected.id() + ":" + trigger,
                            button -> button.withAction(trigger, textAction(kind, updated)));
                    field[0].setInvalid(isUnusable(kind, updated));
                });
        field[0].setInvalid(isUnusable(kind, value));
        if (kind == ActionKind.RUN_COMMAND) {
            screen.completeCommands(field[0]);
        }
        UiButton[] placeholders = new UiButton[1];
        placeholders[0] = builder.button(
                Variant.NEUTRAL, Component.literal("{}"), placeholdersX, UiSidebar.CONTROL_H, "placeholders",
                () -> screen.openActions(placeholders[0], placeholderItems(field[0])));
    }

    /** Each adds a placeholder where the cursor is, and shows what it would be now. */
    private List<Item> placeholderItems(UiTextField field) {
        PlaceholderContext now = PlaceholderContext.current(Minecraft.getInstance());
        return ButtonActions.PLACEHOLDERS.stream()
                .map(name -> {
                    String token = "{" + name + "}";
                    String value = ButtonActions.placeholderValue(name, now);
                    Item item = Item.action(Component.literal(token), () -> {
                        field.insertText(token);
                        screen.focusWidget(field);
                    });
                    return item.withHint(value.isEmpty() ? text("placeholder_empty") : Component.literal(value));
                })
                .toList();
    }

    private static boolean isUnusable(ActionKind kind, String value) {
        return kind == ActionKind.OPEN_URL && !value.isBlank() && !ButtonActions.isUsableLink(value);
    }

    private void addAppearance(UiSidebar builder, ShortcutButton selected) {
        boolean custom = session.isSelectedCustom();
        builder.beginCard(text("section.appearance"), custom ? text("custom") : Component.empty());
        UiStepper stepper = LookControls.add(
                builder,
                screen,
                selected.style(),
                selected.color(),
                selected.size(),
                ButtonIcons.graphic(selected.icon()),
                "size",
                style -> session.editSelected(button -> button.withStyle(style)),
                session::previewSelectedColor,
                size -> session.editSelected(button -> button.withSize(size)));
        if (custom) {
            Component reset = text("reset_look");
            builder.button(Variant.NEUTRAL, reset, stepper.getX() + stepper.getWidth() + 4,
                    builder.widthFor(reset), "reset_look", () -> screen.edit(session::resetSelectedLook));
        }
        builder.nextRow();

        builder.endCard();
    }

    private void addShowIn(UiSidebar builder, ShortcutButton selected) {
        boolean custom = session.hasSelectedCustomShowIn();
        builder.beginCard(text("scope"), custom ? text("custom") : Component.empty());
        ShowInControls.add(
                builder,
                screen,
                text("menus"),
                "scope",
                selected.showIn(),
                showIn -> {
                    session.editSelected(button -> button.withShowIn(showIn));
                    screen.canvas().switchToShow(session.selected());
                },
                custom ? () -> {
                    session.resetSelectedShowIn();
                    screen.canvas().switchToShow(session.selected());
                } : null);
        IslandControls.addForButton(builder, screen, session, selected.islands());
        if (session.isSelectedHiddenByPreset()) {
            builder.paragraph(text("hidden_by_preset"));
        } else if (session.isSelectedLimitedByPreset()) {
            builder.paragraph(text("limited_by_preset"));
        }
        builder.endCard();
    }

    private void addPlacement(UiSidebar builder, ShortcutButton selected) {
        builder.beginCard(text("section.placement"), Component.empty());
        boolean docked = selected.placement() instanceof Docked;
        builder.label(text("mode"));
        builder.segments(
                "mode",
                text("mode"),
                builder.controlX(),
                builder.controlW(),
                List.of(
                        new Segment(text("mode_docked"), text("tip.mode_docked"), false),
                        new Segment(text("mode_free"), text("tip.mode_free"), false)),
                docked ? 0 : 1,
                index -> {
                    if (index == 0) {
                        session.dockSelected(DockEdge.TOP);
                    } else {
                        screen.undockSelected();
                    }
                });
        builder.nextRow();
        shownAnchor = selected.placement() instanceof Anchored free ? free.anchor() : null;
        switch (selected.placement()) {
            case Docked placement -> addDockControls(builder, selected, placement);
            case Anchored placement -> addFreeControls(builder, selected, placement);
        }
        builder.endCard();
    }

    private void addDockControls(UiSidebar builder, ShortcutButton selected, Docked placement) {
        builder.label(text("edge"));
        DockEdge[] edges = DockEdge.values();
        builder.segments("edge", text("edge"), builder.controlX(), builder.controlW(), enumSegments("edge", edges),
                placement.edge().ordinal(), index -> session.dockSelected(edges[index]));
        builder.nextRow();

        DockPosition position = session.dockPosition(selected.id());
        if (position == null) {
            return;
        }
        int row = position.row() + 1;
        builder.label(text("row"));
        builder.stepper(text("row"), builder.controlX(), row, 1, position.canMoveOutward() ? row + 1 : row, 1,
                "row", value -> screen.edit(() -> session.moveSelectedToNextRow(value > row)));

        int index = position.index() + 1;
        int stepperX = builder.x + builder.w - 50;
        builder.labelAt(text("position"), stepperX - builder.widthFor(text("position")) + 4);
        builder.stepper(text("position"), stepperX, index, 1, position.rowSize(), 1,
                "position", value -> screen.edit(() -> session.moveSelectedInRow(value - index)));
        builder.nextRow();

        if (placement.offsetX() != 0 || placement.offsetY() != 0) {
            Component reset = text("menu.reset_nudge");
            builder.button(Variant.NEUTRAL, reset, builder.controlX(), builder.widthFor(reset), "reset_nudge",
                    () -> screen.edit(session::resetSelectedNudge));
            builder.nextRow();
        }
    }

    private void addFreeControls(UiSidebar builder, ShortcutButton selected, Anchored placement) {
        builder.label(text("anchor"));
        builder.dropdown(enumLabel("anchor", placement.anchor()), "anchor", () -> Arrays.stream(Anchor.values())
                // Also picks the current corner, so that dragging keeps it.
                .map(anchor -> Item.option(
                        enumLabel("anchor", anchor), anchor == placement.anchor(),
                        () -> screen.edit(() -> changeAnchor(anchor))))
                .toList());
        builder.nextRow();

        builder.label(text("offset"));
        int halfW = (builder.controlW() - 8) / 2;
        offsetXField = addOffsetField(builder, selected, builder.controlX(), halfW, placement.offsetX(), true);
        offsetYField = addOffsetField(
                builder, selected, builder.controlX() + halfW + 8, halfW, placement.offsetY(), false);
        builder.nextRow();
    }

    private UiTextField addOffsetField(
            UiSidebar builder, ShortcutButton selected, int x, int width, int value, boolean horizontal) {
        String key = horizontal ? "offset_x" : "offset_y";
        builder.labelAt(text(key), x);
        return builder.field(text(key), x + 10, width - 10, Component.literal("0"), 5, String.valueOf(value), key,
                raw -> onOffsetEdited(selected.id(), horizontal, raw));
    }

    // ── Edits ──────────────────────────────────────────────────────────────────

    /** Whether a drag has moved the button to another corner than the one shown. */
    boolean isShowingOtherAnchor() {
        ShortcutButton selected = session.selected();
        return selected != null
                && selected.placement() instanceof Anchored placement
                && placement.anchor() != shownAnchor;
    }

    /** Shows the live offsets after a nudge or drag without treating them as typed edits. */
    void syncOffsetFields() {
        ShortcutButton selected = session.selected();
        if (offsetXField == null || offsetYField == null
                || selected == null || !(selected.placement() instanceof Anchored placement)) {
            return;
        }
        suppressResponders = true;
        try {
            offsetXField.setValue(String.valueOf(placement.offsetX()));
            offsetYField.setValue(String.valueOf(placement.offsetY()));
        } finally {
            suppressResponders = false;
        }
    }

    /** Measures from another corner without moving the button. */
    private void changeAnchor(Anchor anchor) {
        session.editSelected(button -> button.placement() instanceof Anchored placement
                ? button.withPlacement(ButtonLayout.reanchor(placement, anchor, screen.canvas().geometry()))
                : button);
    }

    private void changeActionKind(ActionKind kind) {
        ShortcutButton selected = session.selected();
        if (selected == null) {
            return;
        }
        ButtonAction current = selected.actionFor(activeTrigger);
        boolean supported = current == null || current.isSupported();
        if (supported && kindOf(current) == kind) {
            return;
        }
        // Buttons of different presets can have the same id, such as those of a copy.
        String key = session.activePreset().id() + ":" + selected.id() + ":" + activeTrigger + ":";
        if (current != null && supported) {
            replacedActions.put(key + kindOf(current), current);
        }
        ButtonAction previous = replacedActions.get(key + kind);
        setAction(previous != null ? previous : defaultAction(kind));
    }

    private void setAction(ButtonAction action) {
        session.editSelected(button -> button.withAction(activeTrigger, action));
    }

    private void onOffsetEdited(String buttonId, boolean isX, String raw) {
        if (suppressResponders) {
            return;
        }
        int offset;
        try {
            offset = Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            return; // Allow transient "-" or empty while typing.
        }
        session.editSelected("offset:" + buttonId + ":" + isX, button -> button.placement() instanceof Anchored a
                ? button.withPlacement(a.withOffset(isX ? offset : a.offsetX(), isX ? a.offsetY() : offset))
                : button);
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    /** A dropdown entry that runs {@code edit} and then rebuilds the editor to show the new values. */
    private Item choice(Component name, boolean selected, Runnable edit) {
        return Item.option(name, selected, () -> {
            if (!selected) {
                screen.edit(edit);
            }
        });
    }

    /** Segments for every value of an enum, with a tooltip for each. */
    private static <E extends Enum<E>> List<Segment> enumSegments(String group, E[] values) {
        return Arrays.stream(values)
                .map(value -> new Segment(enumLabel(group, value), enumLabel("tip." + group, value), false))
                .toList();
    }

    private static Component text(String key, Object... args) {
        return ButtonEditorScreen.text(key, args);
    }

    static Component enumLabel(String group, Enum<?> value) {
        return text(group + "." + value.name().toLowerCase(Locale.ROOT));
    }

    private static ActionKind kindOf(ButtonAction action) {
        return switch (action) {
            case null -> ActionKind.NONE;
            case RunCommand _ -> ActionKind.RUN_COMMAND;
            case CopyText _ -> ActionKind.COPY_TEXT;
            case OpenUrl _ -> ActionKind.OPEN_URL;
            case SwitchPreset _ -> ActionKind.SWITCH_PRESET;
            case SwitchSlotLayout _ -> ActionKind.SWITCH_SLOT_LAYOUT;
            case OpenScreen _ -> ActionKind.OPEN_SCREEN;
            case ToggleSetting _ -> ActionKind.TOGGLE_SETTING;
            case UnknownAction _ -> ActionKind.NONE;
        };
    }

    private ButtonAction defaultAction(ActionKind kind) {
        return switch (kind) {
            case NONE -> null;
            case RUN_COMMAND -> new RunCommand("/warp hub");
            case COPY_TEXT -> new CopyText("{player}");
            case OPEN_URL -> new OpenUrl("https://wiki.hypixel.net");
            case SWITCH_PRESET -> new SwitchPreset(session.firstOtherPresetId());
            case SWITCH_SLOT_LAYOUT -> new SwitchSlotLayout(SlotLayoutList.NEXT);
            case OPEN_SCREEN -> new OpenScreen(ButtonScreens.CONFIG);
            case TOGGLE_SETTING -> new ToggleSetting(ButtonSettings.DEFAULT);
        };
    }

    private static ButtonAction textAction(ActionKind kind, String value) {
        return switch (kind) {
            case COPY_TEXT -> new CopyText(value);
            case OPEN_URL -> new OpenUrl(value);
            default -> new RunCommand(value);
        };
    }
}
