package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IslandScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowOn;
import com.github.kd_gaming1.skyblockenhancements.util.IslandChecklist;
import com.github.kd_gaming1.skyblockenhancements.util.IslandChecklist.Choice;
import com.github.kd_gaming1.skyblockenhancements.util.SkyblockIslands;
import com.github.kdgaming0.enhancedui.layout.UiSidebar;
import com.github.kdgaming0.enhancedui.popup.UiPopupMenu.Item;
import com.github.kdgaming0.enhancedui.widget.UiButton;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Sidebar controls for the SkyBlock islands of a preset, or of one button. */
final class IslandControls {

    private IslandControls() {}

    /** The islands a preset is for, and what is shown on the others. */
    static void addForPreset(UiSidebar builder, ButtonEditorScreen screen, ButtonEditorSession session) {
        builder.label(text("islands"));
        IslandChecklist.add(builder, screen, "preset_islands", () -> withoutIslands(builder, screen, session),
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
        IslandChecklist.add(builder, screen, "choose_islands", () -> text("choose_islands"),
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

    /** An island of another preset cannot be chosen, and names that preset. */
    private static Item withOwner(Choice choice, ButtonEditorScreen screen, ButtonEditorSession session) {
        Preset owner = session.data().presetFor(choice.island());
        return owner == null || owner == session.activePreset()
                ? choice.item()
                : choice.item().withHint(IslandChecklist.usedBy(screen, owner.name())).enabledIf(false);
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
        Component reason = active.areas().isEmpty() && owner != null ? IslandChecklist.usedBy(screen, owner.name()) : text("not_in_preset");
        Item item = choice.item().withHint(reason);
        return choice.chosen() ? item.asMuted() : item.enabledIf(false);
    }

    private static List<String> allIslands(ButtonEditorSession session) {
        Set<String> used = new LinkedHashSet<>();
        for (Preset preset : session.data().presets()) {
            used.addAll(preset.areas());
            preset.buttons().forEach(button -> used.addAll(button.islands().islands()));
        }
        return IslandChecklist.all(used);
    }

    private static Component text(String key, Object... args) {
        return ButtonEditorScreen.text(key, args);
    }
}
