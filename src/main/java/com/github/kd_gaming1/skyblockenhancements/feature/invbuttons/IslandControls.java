package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.IslandScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ShowOn;
import com.github.kd_gaming1.skyblockenhancements.ui.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiPopupMenu.Item;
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

    /** The islands a preset is for, and what is shown everywhere else. */
    static void addForPreset(SidebarBuilder builder, ButtonEditorScreen screen, ButtonEditorSession session) {
        builder.label(text("islands"));
        addChecklist(builder, screen, "preset_islands", "islands.all",
                () -> session.activePreset().areas(), session::toggleIsland, allIslands(session),
                item -> withOwner(item, screen, session));
        if (session.activePreset().areas().isEmpty()) {
            return;
        }
        Preset normal = InventoryButtons.getStore().normalAfterSaving(session.data(), session.openedPresetId());
        builder.paragraph(normal != null ? text("islands.elsewhere", normal.name()) : text("islands.nothing_elsewhere"));
    }

    /** Only offers the islands that the preset is shown on. */
    static void addForButton(
            SidebarBuilder builder, ButtonEditorScreen screen, ButtonEditorSession session, ShowOn current) {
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
        addChecklist(builder, screen, "choose_islands", "choose_islands",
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
            SidebarBuilder builder,
            ButtonEditorScreen screen,
            String tip,
            String emptyKey,
            Supplier<List<String>> chosen,
            Consumer<String> toggle,
            List<String> offered,
            Function<Choice, Item> style) {
        UiButton[] button = new UiButton[1];
        Function<String, Item> itemFor = island -> {
            boolean isChosen = chosen.get().contains(island);
            Item item = Item.check(SkyblockIslands.name(island), isChosen, () -> {
                toggle.accept(island);
                button[0].setMessage(summary(chosen.get(), emptyKey));
            });
            return style.apply(new Choice(island, isChosen, item));
        };
        button[0] = builder.button(
                        Variant.NEUTRAL,
                        summary(chosen.get(), emptyKey),
                        builder.controlX(),
                        builder.controlW(),
                        tip,
                        () -> screen.openChecklist(button[0], () -> offered.stream().map(itemFor).toList()))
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

    private static Component summary(List<String> islands, String emptyKey) {
        return switch (islands.size()) {
            case 0 -> text(emptyKey);
            case 1 -> SkyblockIslands.name(islands.getFirst());
            default -> text("islands.some", islands.size());
        };
    }

    private static Component text(String key, Object... args) {
        return ButtonEditorScreen.text(key, args);
    }
}
