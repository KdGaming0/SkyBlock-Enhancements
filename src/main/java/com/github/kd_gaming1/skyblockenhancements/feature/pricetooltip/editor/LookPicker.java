package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLookPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Look;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.TextLook;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiWidget;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** A grid with an example of every ready-made look. */
final class LookPicker extends UiWidget {

    private static final int COLUMNS = 3;
    private static final int ROW_H = 28;
    private static final int GAP = 3;
    private static final PriceLookPreset[] LOOKS = PriceLookPreset.values();
    private static final int ROWS = Math.ceilDiv(LOOKS.length, COLUMNS);
    static final int HEIGHT = ROWS * ROW_H + (ROWS - 1) * GAP;
    private static final Component[] SAMPLES =
            Arrays.stream(LOOKS).map(LookPicker::sample).toArray(Component[]::new);
    private static final Component[] NAMES = Arrays.stream(LOOKS)
            .map(look -> PriceEditorScreen.text("look." + look.name().toLowerCase(Locale.ROOT)))
            .toArray(Component[]::new);

    private final PriceLookPreset selected;
    private final Consumer<PriceLookPreset> onPick;

    /** {@code selected} is null if it is none of them. */
    LookPicker(UiTheme theme, int x, int y, int w, PriceLookPreset selected, Consumer<PriceLookPreset> onPick) {
        super(theme, x, y, w, HEIGHT, PriceEditorScreen.text("section.look"));
        this.selected = selected;
        this.onPick = onPick;
    }

    private static Component sample(PriceLookPreset preset) {
        PriceStyle style = preset.applyTo(PriceStyle.DEFAULT);
        Look look = style.look();
        TextLook label = style.labelOf(PriceLine.BAZAAR_BUY);
        String prefix = look.symbol().isEmpty() ? "Aa" : look.symbol();
        MutableComponent sample = Component.empty().append(label.text(prefix));
        if (look.columns()) {
            sample.append("   ");
        } else if (!look.afterLabel().isEmpty() && !":".equals(look.afterLabel())) {
            sample.append(label.text(look.afterLabel())).append(" ");
        } else {
            sample.append(" ");
        }
        return sample.append(look.price().text(look.unit().isEmpty() ? "12" : "12c"));
    }

    static Component nameOf(PriceLookPreset preset) {
        return NAMES[preset.ordinal()];
    }

    @Override
    protected void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int hovered = isHovered() ? indexAt(mouseX, mouseY) : -1;
        for (int i = 0; i < LOOKS.length; i++) {
            int col = i % COLUMNS;
            int row = i / COLUMNS;
            int x = tileX(col);
            int y = tileY(row);
            int w = tileW(col);
            // The samples are for a dark tooltip, so they are on black in every theme.
            graphics.fill(x, y, x + w, y + ROW_H, 0xFF000000);
            graphics.fill(x + 1, y + 1, x + w - 1, y + ROW_H - 1, i == hovered ? 0xFF2A2A2A : 0xFF1A1A1A);
            UiDraw.centeredText(graphics, font, SAMPLES[i], x + 1, y + 2, w - 2, 12, 0xFFFFFFFF);
            boolean isSelected = LOOKS[i] == selected;
            int color = isSelected
                    ? UiTheme.ON_DARK.textSelected()
                    : i == hovered ? UiTheme.ON_DARK.textStrong() : UiTheme.ON_DARK.text();
            UiDraw.centeredText(graphics, font, NAMES[i], x + 1, y + 14, w - 2, 12, color);
            if (isSelected) {
                UiDraw.sprite(graphics, theme.selection, x - 1, y - 1, w + 2, ROW_H + 2);
            }
        }
        if (isFocused()) {
            UiDraw.sprite(graphics, theme.selection, getX() - 2, getY() - 2, getWidth() + 4, HEIGHT + 4);
        }
    }

    private int tileX(int col) {
        return getX() + col * (getWidth() + GAP) / COLUMNS;
    }

    private int tileW(int col) {
        return tileX(col + 1) - tileX(col) - GAP;
    }

    private int tileY(int row) {
        return getY() + row * (ROW_H + GAP);
    }

    /** -1 in a gap. */
    private int indexAt(double mouseX, double mouseY) {
        int rowOffset = (int) mouseY - getY();
        int stepY = ROW_H + GAP;
        int row = rowOffset / stepY;
        if (rowOffset < 0 || row >= ROWS || rowOffset % stepY >= ROW_H) {
            return -1;
        }
        for (int col = 0; col < COLUMNS; col++) {
            int x = tileX(col);
            int index = row * COLUMNS + col;
            if (index < LOOKS.length && mouseX >= x && mouseX < x + tileW(col)) {
                return index;
            }
        }
        return -1;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        int index = indexAt(event.x(), event.y());
        if (index >= 0) {
            onPick.accept(LOOKS[index]);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!isActive() || !(event.isLeft() || event.isRight())) {
            return false;
        }
        int next = selected == null ? 0 : selected.ordinal() + (event.isLeft() ? -1 : 1);
        onPick.accept(LOOKS[Math.floorMod(next, LOOKS.length)]);
        return true;
    }
}
