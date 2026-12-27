package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonStore;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiScrollArea;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiSidebar;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiSegmentedControl.Segment;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Sidebar of {@link ButtonEditorScreen} for making a preset. Nothing is added until Create is pressed;
 * until then the preview shows what the preset would start with.
 */
final class NewPresetPanel {

    private final ButtonEditorScreen screen;
    private final ButtonEditorSession session;

    private boolean open;
    private String name = "";
    private boolean basicButtons;

    NewPresetPanel(ButtonEditorScreen screen, ButtonEditorSession session) {
        this.screen = screen;
        this.session = session;
    }

    boolean isOpen() {
        return open;
    }

    void open() {
        open = true;
        name = "";
        basicButtons = false;
    }

    void close() {
        open = false;
    }

    List<ShortcutButton> startingButtons() {
        return basicButtons ? ButtonStore.createStarterPreset().buttons() : List.of();
    }

    void create() {
        session.createPreset(name.isBlank() ? unusedName() : name.trim(), startingButtons());
        close();
    }

    void build(UiScrollArea area) {
        UiSidebar builder = new UiSidebar(screen, area);
        builder.beginCard(text("preset_new"), Component.empty());
        builder.field(
                text("preset_name"),
                builder.x,
                builder.w,
                Component.literal(unusedName()),
                ButtonModel.MAX_PRESET_NAME,
                name,
                "new_preset_name",
                value -> name = value);
        builder.nextRow();

        Component label = text("start_with");
        builder.label(label);
        int segmentsX = builder.x + builder.widthFor(label);
        builder.segments(
                "start_with",
                label,
                segmentsX,
                builder.x + builder.w - segmentsX,
                List.of(new Segment(text("start_empty")), new Segment(text("start_basic"))),
                basicButtons ? 1 : 0,
                index -> basicButtons = index == 1);
        builder.nextRow();
        builder.paragraph(text(basicButtons ? "help_start_basic" : "help_start_empty"));
        builder.y += UiTheme.GAP;

        int w = (builder.w - 2) / 2;
        builder.button(Variant.NEUTRAL, CommonComponents.GUI_CANCEL, builder.x, w, "new_preset_cancel",
                screen::closeNewPreset);
        builder.button(Variant.PRIMARY, text("create"), builder.x + w + 2, w, "new_preset_create",
                screen::createPreset);
        builder.nextRow();
        builder.endCard();
        builder.finish();
    }

    /** The name used if none is typed. */
    private String unusedName() {
        Set<String> taken = session.data().presets().stream().map(Preset::name).collect(Collectors.toSet());
        int number = taken.size() + 1;
        while (taken.contains(text("new_preset", number).getString())) {
            number++;
        }
        return text("new_preset", number).getString();
    }

    private static Component text(String key, Object... args) {
        return ButtonEditorScreen.text(key, args);
    }
}
