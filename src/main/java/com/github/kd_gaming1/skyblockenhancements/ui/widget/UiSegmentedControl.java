package com.github.kd_gaming1.skyblockenhancements.ui.widget;

import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A row of 2–5 options with exactly one selected, which looks pressed in. */
public final class UiSegmentedControl extends UiWidget {

    /** One option. {@code tooltip} may be null. {@code dimmed} is for options that have nothing set. */
    public record Segment(Component text, Component tooltip, boolean dimmed) {

        public Segment(Component text) {
            this(text, null, false);
        }
    }

    private final List<Segment> segments;
    private final IntConsumer onSelect;
    /** Where each segment starts, and the end of the last one, relative to this widget. */
    private final int[] edges;
    private int selected;
    private int tooltipSegment = -1;

    public UiSegmentedControl(
            UiTheme theme,
            int x,
            int y,
            int w,
            int h,
            Component name,
            List<Segment> segments,
            int selected,
            IntConsumer onSelect) {
        super(theme, x, y, w, h, name);
        this.segments = List.copyOf(segments);
        this.selected = selected;
        this.onSelect = onSelect;
        this.edges = computeEdges();
    }

    /** Shows another option as selected, without calling the listener. */
    public void setSelected(int index) {
        selected = index;
    }

    /** Segments share the space left over after their text, so longer names get wider segments. */
    private int[] computeEdges() {
        int count = segments.size();
        int[] result = new int[count + 1];
        int textTotal = 0;
        for (Segment segment : segments) {
            textTotal += font.width(segment.text());
        }
        int textSoFar = 0;
        int spare = getWidth() - textTotal;
        for (int i = 0; i < count; i++) {
            textSoFar += font.width(segments.get(i).text());
            result[i + 1] = textSoFar + spare * (i + 1) / count;
        }
        return result;
    }

    @Override
    protected void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int y = getY();
        int h = getHeight();
        int hovered = active && isHovered() ? segmentAt(mouseX) : -1;
        updateTooltip(hovered);

        for (int i = 0; i < segments.size(); i++) {
            int x = getX() + edges[i];
            int w = edges[i + 1] - edges[i];
            Segment segment = segments.get(i);
            UiDraw.sprite(graphics, i == selected ? theme.inset() : theme.card(), x, y, w, h);
            int color = segment.dimmed() || !active ? theme.colors().textFaint() : theme.colors().text();
            if (i == selected && active) {
                color = theme.colors().textSelected();
            } else if (i == hovered) {
                UiDraw.sprite(graphics, theme.cardHover(), x, y, w, h);
                color = theme.colors().textStrong();
            }
            theme.drawCenteredText(graphics, font, segment.text(), x + 1, y, w - 2, h, color);
        }
        if (isFocused()) {
            UiDraw.sprite(graphics, theme.selection, getX(), y, getWidth(), h);
        }
    }

    private void updateTooltip(int hovered) {
        if (hovered == tooltipSegment) {
            return;
        }
        tooltipSegment = hovered;
        Component text = hovered >= 0 ? segments.get(hovered).tooltip() : null;
        setTooltip(text != null ? Tooltip.create(text) : null);
    }

    private int segmentAt(double mouseX) {
        for (int i = 0; i < segments.size() - 1; i++) {
            if (mouseX < getX() + edges[i + 1]) {
                return i;
            }
        }
        return segments.size() - 1;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        select(segmentAt(event.x()));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!isActive() || !(event.isLeft() || event.isRight())) {
            return false;
        }
        select(Math.clamp(selected + (event.isLeft() ? -1 : 1), 0, segments.size() - 1));
        return true;
    }

    private void select(int index) {
        if (index != selected) {
            selected = index;
            onSelect.accept(index);
        }
    }
}
