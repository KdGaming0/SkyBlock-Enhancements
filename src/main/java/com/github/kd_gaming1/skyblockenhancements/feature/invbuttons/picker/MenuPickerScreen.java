package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MenuTitle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowIn;
import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.dialog.UiSearchDialog;
import com.github.kdgaming0.enhancedui.widget.UiButton;
import com.github.kdgaming0.enhancedui.widget.UiButton.Variant;
import com.github.kdgaming0.enhancedui.widget.UiRow;
import com.github.kdgaming0.enhancedui.widget.UiRowContent;
import com.github.kdgaming0.enhancedui.widget.UiTextField;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Picks menus by title: recently opened ones, any part of a title, or a regular expression. */
public final class MenuPickerScreen extends UiSearchDialog {

    private static final int REGEX_W = 22;

    private final Consumer<List<MenuTitle>> onPick;
    private final Set<MenuTitle> chosen;
    /** Listed first. Unticking one leaves it there, so it does not jump away from under the mouse. */
    private final List<MenuTitle> listedFirst;
    private boolean regex;

    public MenuPickerScreen(Screen parent, List<MenuTitle> current, Consumer<List<MenuTitle>> onPick) {
        super(ButtonEditorScreen.THEME, text("menus.title"), parent, text("menus.search"));
        this.chosen = new LinkedHashSet<>(current);
        this.listedFirst = new ArrayList<>(chosen);
        this.onPick = onPick;
    }

    public static Component label(MenuTitle menu) {
        return switch (menu.match()) {
            case EXACT -> Component.literal(menu.text());
            case CONTAINS -> text("menus.contains_entry", menu.text());
            case REGEX -> text("menus.regex_entry", menu.text());
        };
    }

    @Override
    protected int searchControlsWidth() {
        return REGEX_W;
    }

    @Override
    protected void addSearchControls(int x, int y) {
        UiButton[] button = new UiButton[1];
        button[0] = add("regex", new UiButton(
                theme(), Variant.NEUTRAL, x, y, REGEX_W, UiTheme.CONTROL_H, Component.literal(".*"), () -> {
                    regex = !regex;
                    button[0].setSelected(regex);
                    rebuildList(false);
                }));
        button[0].setSelected(regex);
        button[0].setTooltip(Tooltip.create(text("menus.regex_tip")));
    }

    private UiTextField searchField() {
        return (UiTextField) controls().find("search");
    }

    private MenuTitle typed() {
        return regex ? MenuTitle.matching(query) : MenuTitle.containing(query);
    }

    @Override
    protected void addRows() {
        MenuTitle typed = typed();
        boolean searching = !typed.text().isEmpty();
        searchField().setInvalid(searching && !typed.isValid());

        List<MenuTitle> first = listedFirst.stream()
                .filter(menu -> !searching || typed.matches(menu.text()))
                .toList();
        List<MenuTitle> recent = new ArrayList<>();
        MenuTitle inventory = MenuTitle.exactly(ShowIn.INVENTORY_TITLE);
        if (!searching || typed.matches(inventory.text())) {
            recent.add(inventory);
        }
        for (String title : RecentMenus.recent()) {
            // The full title is what a regular expression sees in-game.
            if (!searching || typed.matches(title)) {
                recent.add(MenuTitle.exactly(MenuTitle.withoutPage(title)));
            }
        }
        recent.removeAll(listedFirst);

        if (typed.isValid() && !listedFirst.contains(typed)) {
            Component name = text(regex ? "menus.add_regex" : "menus.add_text", typed.text());
            addRow(new UiRowContent(name).asAdd(), _ -> addTyped());
            addGap();
        }
        addMenus(text("menus.chosen"), first);
        addMenus(text("menus.recent"), recent);
        if (searching && !typed.isValid()) {
            addHint(text("menus.invalid_regex"));
        } else if (!searching && RecentMenus.recent().isEmpty()) {
            addHint(text("menus.none_opened"));
        }
    }

    private void addMenus(Component group, List<MenuTitle> menus) {
        if (menus.isEmpty()) {
            return;
        }
        addGroup(group);
        for (MenuTitle menu : menus) {
            UiRow[] row = new UiRow[1];
            row[0] = addRow(new UiRowContent(label(menu)).withCheckBox(), _ -> {
                boolean added = chosen.add(menu);
                if (!added) {
                    chosen.remove(menu);
                }
                row[0].setSelected(added);
                updateConfirm();
            });
            row[0].setSelected(chosen.contains(menu));
        }
        addGap();
    }

    private void addTyped() {
        MenuTitle typed = typed();
        chosen.add(typed);
        if (!listedFirst.contains(typed)) {
            listedFirst.add(typed);
        }
        searchField().setValue(""); // Also rebuilds the list.
    }

    /** Adds what was typed, or finishes if there is nothing to add. */
    @Override
    protected void onEnter() {
        if (typed().text().isEmpty()) {
            super.onEnter();
        } else if (typed().isValid()) {
            addTyped();
        }
    }

    private int cachedInfoCount = -1;
    private Component cachedInfo = Component.empty();

    @Override
    protected Component info() {
        int count = chosen.size();
        if (count != cachedInfoCount) {
            cachedInfoCount = count;
            cachedInfo = text("menus.count", count);
        }
        return cachedInfo;
    }

    @Override
    protected boolean canConfirm() {
        return !chosen.isEmpty();
    }

    @Override
    protected Component confirmText() {
        return CommonComponents.GUI_DONE;
    }

    @Override
    protected void confirm() {
        onPick.accept(List.copyOf(chosen));
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.invbuttons.picker." + key, args);
    }
}
