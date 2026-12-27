package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker;

import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiOptionRow;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Picks one entry from a grouped list, such as a screen to open or a setting to toggle. */
public final class ChoicePickerScreen extends PickerScreen {

    /** {@code info} is shown on the right, brighter if {@code infoOn}. {@code picture} is null for text only. */
    public record Choice(
            String id, Component name, Component info, boolean infoOn, ItemStack item, Supplier<Identifier> picture) {

        public static Choice withItem(String id, Component name, ItemStack item) {
            return new Choice(id, name, Component.empty(), false, item, () -> null);
        }

        public static Choice withPicture(String id, Component name, Supplier<Identifier> picture) {
            return new Choice(id, name, Component.empty(), false, ItemStack.EMPTY, picture);
        }

        public static Choice withState(String id, Component name, boolean on) {
            Component info = on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
            return new Choice(id, name, info, on, ItemStack.EMPTY, null);
        }
    }

    public record Group(Component name, List<Choice> choices) {}

    private final List<Group> groups;
    private final String key;
    private final Component cachedInfo;
    private final Consumer<String> onPick;
    private final Runnable onRemoved;
    private final Map<String, UiOptionRow> rows = new LinkedHashMap<>();
    private String selectedId;
    private boolean opened;

    /** {@code key} chooses the texts. {@code onRemoved} runs whenever the screen closes. */
    public ChoicePickerScreen(
            Screen parent,
            String key,
            List<Group> groups,
            String currentId,
            Consumer<String> onPick,
            Runnable onRemoved) {
        super(parent, text(key + ".title"), text(key + ".search"), text("select"));
        this.key = key;
        this.groups = groups;
        int total = 0;
        for (int i = 0, n = groups.size(); i < n; i++) {
            total += groups.get(i).choices().size();
        }
        this.cachedInfo = text(key + ".count", total);
        this.selectedId = currentId;
        this.onPick = onPick;
        this.onRemoved = onRemoved;
    }

    @Override
    protected void init() {
        super.init();
        UiOptionRow current = rows.get(selectedId);
        if (!opened && current != null) {
            scrollTo(current);
        }
        opened = true;
    }

    @Override
    protected void addRows() {
        rows.clear();
        String search = query.trim().toLowerCase(Locale.ROOT);
        for (Group group : groups) {
            // Searching for a mod shows everything it has.
            boolean wholeGroup = group.name().getString().toLowerCase(Locale.ROOT).contains(search);
            List<Choice> matching = group.choices().stream()
                    .filter(choice -> wholeGroup
                            || choice.name().getString().toLowerCase(Locale.ROOT).contains(search))
                    .toList();
            if (matching.isEmpty()) {
                continue;
            }
            addGroup(group.name());
            matching.forEach(this::addChoice);
            addGap();
        }
        if (rows.isEmpty()) {
            addHint(text("nothing_found"));
        }
    }

    private void addChoice(Choice choice) {
        int h = choice.picture() != null ? UiTheme.SLOT_SIZE : 14;
        UiOptionRow row = newRow(h, choice.name(), choice.info(), choice.infoOn(), doubleClick -> {
            // Two quick clicks on different rows also count as a double click.
            boolean confirms = doubleClick && choice.id().equals(selectedId);
            select(choice.id());
            if (confirms) {
                confirmAndClose();
            }
        });
        if (choice.picture() != null) {
            row.withPicture(choice.item(), choice.picture());
        }
        row.setSelected(choice.id().equals(selectedId));
        rows.put(choice.id(), addRow(row));
    }

    private void select(String id) {
        selectedId = id;
        rows.forEach((rowId, row) -> row.setSelected(rowId.equals(id)));
        updateConfirm();
    }

    /** Picks the only match, so typing a name and pressing Enter is enough. */
    @Override
    protected void onEnter() {
        if (rows.size() == 1) {
            select(rows.keySet().iterator().next());
        }
        super.onEnter();
    }

    @Override
    protected Component info() {
        return cachedInfo;
    }

    /** False while the current one is missing, so it is not saved again by accident. */
    @Override
    protected boolean canConfirm() {
        return groups.stream().anyMatch(
                group -> group.choices().stream().anyMatch(choice -> choice.id().equals(selectedId)));
    }

    @Override
    protected void confirm() {
        onPick.accept(selectedId);
    }

    @Override
    public void removed() {
        super.removed();
        onRemoved.run();
    }
}
