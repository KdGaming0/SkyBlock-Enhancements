package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorScreen;
import com.github.kdgaming0.enhancedui.UiGraphic;
import com.github.kdgaming0.enhancedui.UiTexts;
import com.github.kdgaming0.enhancedui.UiTheme.Colors;
import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.dialog.UiSearchDialog;
import com.github.kdgaming0.enhancedui.widget.UiRow;
import com.github.kdgaming0.enhancedui.widget.UiRowContent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Picks one entry from a grouped list, such as a screen to open or a setting to toggle. */
public final class ChoicePickerScreen extends UiSearchDialog {

    /** {@code info} is shown on the right, brighter if {@code infoOn}. {@code picture} may be null. */
    public record Choice(String id, Component name, Component info, boolean infoOn, UiGraphic picture) {

        public static Choice withItem(String id, Component name, ItemStack item) {
            return new Choice(id, name, Component.empty(), false, UiGraphic.of(item));
        }

        /** {@code picture} is only asked once the choice is on screen, and may return null. */
        public static Choice withPicture(String id, Component name, Supplier<Identifier> picture) {
            int size = UiTheme.ICON_SIZE;
            return new Choice(id, name, Component.empty(), false, (graphics, x, y) -> {
                Identifier texture = picture.get();
                if (texture != null) {
                    graphics.blit(GuiPipeline.TEXTURED, texture, x, y, 0f, 0f, size, size, size, size);
                }
            });
        }

        public static Choice withState(String id, Component name, boolean on) {
            Component info = on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
            return new Choice(id, name, info, on, null);
        }
    }

    public record Group(Component name, List<Choice> choices) {}

    private final List<Group> groups;
    private final Component cachedInfo;
    private final Consumer<String> onPick;
    private final Runnable onRemoved;
    private final Map<String, UiRow> rows = new LinkedHashMap<>();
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
        super(ButtonEditorScreen.THEME, text(key + ".title"), parent, text(key + ".search"));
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
    protected void onBuilt() {
        UiRow current = rows.get(selectedId);
        if (!opened && current != null) {
            scrollTo(current);
        }
        opened = true;
    }

    @Override
    protected void addRows() {
        rows.clear();
        for (Group group : groups) {
            // Searching for a mod shows everything it has.
            boolean wholeGroup = matches(group.name());
            List<Choice> matching = group.choices().stream()
                    .filter(choice -> wholeGroup || matches(choice.name()))
                    .toList();
            if (matching.isEmpty()) {
                continue;
            }
            addGroup(group.name());
            matching.forEach(this::addChoice);
            addGap();
        }
    }

    private void addChoice(Choice choice) {
        UiRowContent content = new UiRowContent(choice.name())
                .withInfo(choice.info(), choice.infoOn() ? Colors::text : Colors::textFaint);
        if (choice.picture() != null) {
            content.withPicture(choice.picture());
        }
        UiRow row = addRow(content, doubleClick -> {
            // Two quick clicks on different rows also count as a double click.
            boolean confirms = doubleClick && choice.id().equals(selectedId);
            select(choice.id());
            if (confirms) {
                confirmAndClose();
            }
        });
        rows.put(choice.id(), row.setSelected(choice.id().equals(selectedId)));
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
    protected Component confirmText() {
        return UiTexts.SELECT;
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

    private static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.invbuttons.picker." + key, args);
    }
}
