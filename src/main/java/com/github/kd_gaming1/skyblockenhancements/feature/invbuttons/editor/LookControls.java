package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.ui.UiGraphic;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiSidebar;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiStepper;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.network.chat.Component;

/** Sidebar controls for style, color and size, for one button or as the preset's default. */
final class LookControls {

    private static final int SIZE_STEP = 2;

    private LookControls() {}

    /**
     * {@code icon} is shown on every style, unless it is null. {@code previewColor} gets every color passed over in the picker.
     * Returns the size control, and leaves it to the caller to end that row.
     */
    static UiStepper add(
            UiSidebar builder,
            ButtonEditorScreen screen,
            ButtonStyle style,
            int color,
            int size,
            UiGraphic icon,
            String sizeTip,
            Consumer<ButtonStyle> onStyle,
            IntConsumer previewColor,
            IntConsumer onSize) {
        builder.label(text("style"), StyleSwatchPicker.HEIGHT);
        builder.add("style", new StyleSwatchPicker(
                ButtonEditorScreen.THEME,
                builder.controlX(),
                builder.y,
                text("style"),
                style,
                color,
                icon,
                picked -> screen.edit(() -> onStyle.accept(picked))));
        builder.nextRow(StyleSwatchPicker.HEIGHT);
        if (style == ButtonStyle.COLOR) {
            builder.label(text("color"));
            builder.color(color, previewColor);
            builder.nextRow();
        }

        builder.label(text("size"));
        return builder.stepper(
                text("size"),
                builder.controlX(),
                size,
                ButtonModel.MIN_BUTTON_SIZE,
                ButtonModel.MAX_BUTTON_SIZE,
                SIZE_STEP,
                sizeTip,
                picked -> screen.edit(() -> onSize.accept(picked)));
    }

    private static Component text(String key) {
        return ButtonEditorScreen.text(key);
    }
}
