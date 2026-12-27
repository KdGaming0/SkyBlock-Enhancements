package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IslandScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowOn;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiSidebar;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiPopupMenu.Item;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import com.github.kd_gaming1.skyblockenhancements.util.SkyblockIslands;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Sidebar controls for the SkyBlock islands of a preset, or of one button. */
final class IslandControls {

    /** How much of the name of another preset fits beside the name of an island. */
    private static final int MAX_OWNER_W = 90;

    private IslandControls() {}

    /** The islands a preset is for, and what is shown on the others. */
    static void addForPreset(UiSidebar builder, ButtonEditorScreen screen, ButtonEditorSession session) {
        builder.label(text("islands"));
        addChecklist(builder, screen, "preset_islands", () -> withoutIslands(builder, screen, session),
                () -> session.activePreset().areas(), session::toggleIsland, allIslands(session),
                item -> withOwner(item, screen, session));
        Component explanation = explainIslands(session);
        if (explanation != null) {
            builder.paragraph(explanation);
        }
    }

    /** Where a preset without islands is shown: everywhere that no other preset is for, if it is the normal one. */
    private static Component withoutIslands(
            UiSidebar builder, ButtonEditorScreen screen, ButtonEditorSession session) {
        if (normalPreset(session) != session.activePreset()) {
            return text("islands.none");
        }
        List<String> taken = session.data().islandsWithPreset();
        if (taken.isEmpty()) {
            return text("islands.all");
        }
        if (taken.size() > 1) {
            return text("islands.all_except.some", taken.size());
        }
        Component named = text("islands.all_except", SkyblockIslands.name(taken.getFirst()));
        boolean fits = screen.getFont().width(named) <= UiButton.dropdownTextWidth(builder.controlW());
        return fits ? named : text("islands.all_except.one");
    }

    /** Null if the preset is simply shown everywhere. */
    private static Component explainIslands(ButtonEditorSession session) {
        Preset active = session.activePreset();
        Preset normal = normalPreset(session);
        if (!active.areas().isEmpty()) {
            return normal != null ? text("islands.elsewhere", normal.name()) : text("islands.nothing_elsewhere");
        }
        if (normal != active) {
            return text("islands.only_by_hand", normal.name());
        }
        List<String> taken = session.data().islandsWithPreset();
        return switch (taken.size()) {
            case 0 -> null;
            case 1 -> text("islands.has_preset", SkyblockIslands.name(taken.getFirst()),
                    session.data().presetFor(taken.getFirst()).name());
            default -> text("islands.have_presets");
        };
    }

    /** The preset for everywhere without one of its own. Null if all have islands, so never for one without. */
    private static Preset normalPreset(ButtonEditorSession session) {
        return InventoryButtons.getStore().normalAfterSaving(session.data(), session.openedPresetId());
    }

    /** Only offers the islands that the preset is shown on. */
    static void addForButton(
            UiSidebar builder, ButtonEditorScreen screen, ButtonEditorSession session, ShowOn current) {
        List<String> presetIslands = session.activePreset().areas();
        builder.label(text("islands"));
        UiButton scopes = builder.dropdown(
                ButtonInspector.enumLabel("island_scope", current.scope()),
                "button_islands",
                () -> Arrays.stream(IslandScope.values())
                        .map(scope -> Item.option(
                                ButtonInspector.enumLabel("island_scope", scope),
                                scope == current.scope(),
                                () -> screen.edit(() -> session.editSelected(
                                        button -> button.withIslands(new ShowOn(scope, current.islands()))))))
                        .toList());
        builder.nextRow();
        if (current.scope() == IslandScope.ALL) {
            if (presetIslands.size() == 1) {
                scopes.active = false; // There is nothing to choose from.
                scopes.setTooltip(
                        Tooltip.create(text("tip.one_island", SkyblockIslands.name(presetIslands.getFirst()))));
            }
            return;
        }
        List<String> offered = allIslands(session).stream()
                .filter(island -> presetIslands.isEmpty()
                        || presetIslands.contains(island)
                        || current.islands().contains(island))
                .toList();
        addChecklist(builder, screen, "choose_islands", () -> text("choose_islands"),
                () -> session.selected().islands().islands(),
                island -> session.editSelected(button -> button.withIslands(button.islands().toggle(island))),
                offered,
                choice -> withoutPreset(choice, screen, session));
        Component problem = problem(session, current);
        if (problem != null) {
            builder.paragraph(problem);
        }
    }

    /** Why a button is shown nowhere, or that its choice changes nothing. Null if all is well. */
    private static Component problem(ButtonEditorSession session, ShowOn current) {
        boolean only = current.scope() == IslandScope.ONLY_ON;
        if (current.islands().isEmpty()) {
            return text(only ? "no_islands_only_on" : "no_islands_not_on");
        }
        if (session.data().isShownAnywhere(session.activePreset(), current)) {
            return null;
        }
        if (!only) {
            return text("hidden_not_on");
        }
        return current.islands().size() == 1
                ? text("hidden_only_on", SkyblockIslands.name(current.islands().getFirst()))
                : text("hidden_only_on.some");
    }

    private record Choice(String island, boolean chosen, Item item) {}

    /** {@code offered} cannot change while the list is open. */
    private static void addChecklist(
            UiSidebar builder,
            ButtonEditorScreen screen,
            String tip,
            Supplier<Component> whenEmpty,
            Supplier<List<String>> chosen,
            Consumer<String> toggle,
            List<String> offered,
            Function<Choice, Item> style) {
        UiButton[] button = new UiButton[1];
        Function<String, Item> itemFor = island -> {
            boolean isChosen = chosen.get().contains(island);
            Item item = Item.check(SkyblockIslands.name(island), isChosen, () -> {
                toggle.accept(island);
                button[0].setMessage(summary(chosen.get(), whenEmpty));
            });
            return style.apply(new Choice(island, isChosen, item));
        };
        button[0] = builder.button(
                        Variant.NEUTRAL,
                        summary(chosen.get(), whenEmpty),
                        builder.controlX(),
                        builder.controlW(),
                        tip,
                        () -> screen.openChecklist(
                                tip, button[0], () -> offered.stream().map(itemFor).toList()))
                .asDropdown();
        builder.nextRow();
    }

    /** An island of another preset cannot be chosen, and names that preset. */
    private static Item withOwner(Choice choice, ButtonEditorScreen screen, ButtonEditorSession session) {
        Preset owner = session.data().presetFor(choice.island());
        return owner == null || owner == session.activePreset()
                ? choice.item()
                : choice.item().withHint(usedBy(screen, owner)).enabledIf(false);
    }

    /**
     * An island the preset is not shown on can only be taken off a button. It is kept until then, so that
     * removing it from the preset by mistake does not change any buttons.
     */
    private static Item withoutPreset(Choice choice, ButtonEditorScreen screen, ButtonEditorSession session) {
        Preset active = session.activePreset();
        if (session.data().isShownOn(active, choice.island())) {
            return choice.item();
        }
        Preset owner = session.data().presetFor(choice.island());
        Component reason = active.areas().isEmpty() && owner != null ? usedBy(screen, owner) : text("not_in_preset");
        Item item = choice.item().withHint(reason);
        return choice.chosen() ? item.asMuted() : item.enabledIf(false);
    }

    private static Component usedBy(ButtonEditorScreen screen, Preset owner) {
        return UiDraw.fitText(screen.getFont(), text("islands.used_by", owner.name()), MAX_OWNER_W);
    }

    /** All known islands, and any others that are in use or that the player is on. */
    private static List<String> allIslands(ButtonEditorSession session) {
        Set<String> islands = new LinkedHashSet<>(SkyblockIslands.KNOWN);
        if (HypixelLocationState.getIsland() != null) {
            islands.add(HypixelLocationState.getIsland());
        }
        for (Preset preset : session.data().presets()) {
            islands.addAll(preset.areas());
            preset.buttons().forEach(button -> islands.addAll(button.islands().islands()));
        }
        return List.copyOf(islands);
    }

    private static Component summary(List<String> islands, Supplier<Component> whenEmpty) {
        return switch (islands.size()) {
            case 0 -> whenEmpty.get();
            case 1 -> SkyblockIslands.name(islands.getFirst());
            default -> text("islands.some", islands.size());
        };
    }

    private static Component text(String key, Object... args) {
        return ButtonEditorScreen.text(key, args);
    }
}
