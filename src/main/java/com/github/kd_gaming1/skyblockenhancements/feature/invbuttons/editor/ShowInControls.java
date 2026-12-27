package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MenuTitle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ScreenScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowIn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker.MenuPickerScreen;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiSidebar;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiPopupMenu.Item;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton.Variant;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Sidebar controls for which menus something is shown in, for one button or as the preset's default. */
final class ShowInControls {

    private ShowInControls() {}

    /** {@code reset} is null if there is nothing to reset. */
    static void add(
            UiSidebar builder,
            ButtonEditorScreen screen,
            Component label,
            String tip,
            ShowIn current,
            Consumer<ShowIn> onChange,
            Runnable reset) {
        Consumer<ShowIn> change = showIn -> screen.edit(() -> onChange.accept(showIn));
        Component resetText = text("reset_look");
        int resetW = reset != null ? builder.widthFor(resetText) + 3 : 0;
        builder.label(label);
        builder.dropdown(
                ButtonInspector.enumLabel("scope", current.scope()),
                tip,
                builder.controlW() - resetW,
                () -> Arrays.stream(ScreenScope.values())
                        .map(scope -> Item.option(
                                ButtonInspector.enumLabel("scope", scope),
                                scope == current.scope(),
                                () -> pickScope(screen, current, scope, change)))
                        .toList());
        if (reset != null) {
            builder.button(Variant.NEUTRAL, resetText, builder.controlX() + builder.controlW() - resetW + 3,
                    resetW - 3, "reset_scope", () -> screen.edit(reset));
        }
        builder.nextRow();
        if (current.scope().usesMenus()) {
            addMenus(builder, screen, current, change);
        }
    }

    private static void addMenus(
            UiSidebar builder, ButtonEditorScreen screen, ShowIn current, Consumer<ShowIn> change) {
        int removeX = builder.controlX() + builder.controlW() - UiSidebar.CONTROL_H;
        for (MenuTitle menu : current.menus()) {
            builder.labelAt(
                    MenuPickerScreen.label(menu), builder.controlX() + 4, removeX - builder.controlX() - 8);
            builder.button(Variant.NEUTRAL, Component.literal("×"), removeX, UiSidebar.CONTROL_H, "remove_menu",
                    () -> change.accept(current.without(menu)));
            builder.nextRow();
        }
        if (current.menus().isEmpty()) {
            builder.paragraph(text(current.scope() == ScreenScope.ONLY_IN ? "no_menus_only_in" : "no_menus_not_in"));
        }
        builder.button(Variant.NEUTRAL, text("choose_menus"), builder.controlX(), builder.controlW(), "choose_menus",
                () -> openPicker(screen, current.menus(), menus -> change.accept(new ShowIn(current.scope(), menus))));
        builder.nextRow();
    }

    /** Asks for the menus first where the scope needs some, so that Cancel changes nothing. */
    private static void pickScope(
            ButtonEditorScreen screen, ShowIn current, ScreenScope scope, Consumer<ShowIn> change) {
        if (scope == current.scope()) {
            return;
        }
        if (scope.usesMenus() && current.menus().isEmpty()) {
            openPicker(screen, List.of(), menus -> change.accept(new ShowIn(scope, menus)));
        } else {
            change.accept(new ShowIn(scope, current.menus()));
        }
    }

    private static void openPicker(
            ButtonEditorScreen screen, List<MenuTitle> menus, Consumer<List<MenuTitle>> onPick) {
        Minecraft.getInstance().gui.setScreen(new MenuPickerScreen(screen, menus, onPick));
    }

    private static Component text(String key) {
        return ButtonEditorScreen.text(key);
    }
}
