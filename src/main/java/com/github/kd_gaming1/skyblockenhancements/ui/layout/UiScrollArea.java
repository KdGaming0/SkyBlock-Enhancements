package com.github.kd_gaming1.skyblockenhancements.ui.layout;

import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractContainerWidget;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Clipped area that scrolls its widgets and text vertically. Add everything at the position it has
 * when scrolled to the top, and then call {@link #setContentHeight}. Override {@link #renderContent} for
 * anything else.
 */
public class UiScrollArea extends AbstractContainerWidget {

    public static final int SCROLLBAR_W = 4;

    private static final int SCROLL_RATE = 18;

    private record Text(FormattedCharSequence text, int x, int y, ToIntFunction<UiTheme.Colors> color) {}

    private record Card(int x, int y, int w, int h) {}

    private record Line(int x, int y, int w) {}

    private record Child(AbstractWidget widget, int baseY) {}

    private final UiTheme theme;
    private final List<Child> placed = new ArrayList<>();
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private final List<Text> texts = new ArrayList<>();
    private final List<Card> cards = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private int contentHeight;

    public UiScrollArea(UiTheme theme, int x, int y, int w, int h, Component name) {
        super(x, y, w, h, name, AbstractScrollArea.defaultSettings(SCROLL_RATE));
        this.theme = theme;
    }

    public <T extends AbstractWidget> T add(T widget) {
        placed.add(new Child(widget, widget.getY()));
        widgets.add(widget);
        return widget;
    }

    /** {@code color} is asked for while drawing, since the user can switch the theme at any time. */
    public void addText(FormattedCharSequence text, int x, int y, ToIntFunction<UiTheme.Colors> color) {
        texts.add(new Text(text, x, y, color));
    }

    /** Adds a card behind everything else. */
    public void addCard(int x, int y, int w, int h) {
        cards.add(new Card(x, y, w, h));
    }

    public void addLine(int x, int y, int w) {
        lines.add(new Line(x, y, w));
    }

    /** How far the content reaches down from the top of this area, which is how far it can scroll. */
    public void setContentHeight(int height) {
        contentHeight = height;
    }

    /** Draws behind the widgets. {@code scroll} is how far the content has moved up. */
    protected void renderContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int scroll) {}

    //? if >=26.4 {
    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        beginContent(graphics, graphics.mouseX(), graphics.mouseY());
        int top = getY();
        int bottom = top + getHeight();
        for (int i = 0, n = widgets.size(); i < n; i++) {
            AbstractWidget widget = widgets.get(i);
            if (needsRendering(widget, top, bottom)) {
                widget.extractRenderState(graphics);
            }
        }
        endContent(graphics, graphics.mouseX(), graphics.mouseY());
    }
    //?} else {
    /*@Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        beginContent(graphics, mouseX, mouseY);
        int top = getY();
        int bottom = top + getHeight();
        for (int i = 0, n = widgets.size(); i < n; i++) {
            AbstractWidget widget = widgets.get(i);
            if (needsRendering(widget, top, bottom)) {
                widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
        }
        endContent(graphics, mouseX, mouseY);
    }
    *///?}

    /** A widget only notices while it is drawn that the mouse left it, so one that scrolls out of view is drawn once more. */
    private static boolean needsRendering(AbstractWidget widget, int top, int bottom) {
        return widget.isHovered() || (widget.getY() + widget.getHeight() > top && widget.getY() < bottom);
    }

    private void beginContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int top = getY();
        int bottom = top + getHeight();
        // The game compares each element with all earlier ones in its stratum, so start a new one.
        graphics.nextStratum();
        graphics.enableScissor(getX(), top, getX() + getWidth(), bottom);
        int scroll = (int) scrollAmount();
        UiTheme.Colors colors = theme.colors();
        for (int i = 0, n = cards.size(); i < n; i++) {
            Card card = cards.get(i);
            int y = card.y() - scroll;
            if (y + card.h() > top && y < bottom) {
                UiDraw.sprite(graphics, theme.card(), card.x(), y, card.w(), card.h());
            }
        }
        int lineColor = colors.line();
        for (int i = 0, n = lines.size(); i < n; i++) {
            Line line = lines.get(i);
            int y = line.y() - scroll;
            if (y >= top && y < bottom) {
                graphics.fill(line.x(), y, line.x() + line.w(), y + 1, lineColor);
            }
        }
        renderContent(graphics, mouseX, mouseY, scroll);
        Font font = Minecraft.getInstance().font;
        boolean shadow = colors.textShadow();
        for (int i = 0, n = texts.size(); i < n; i++) {
            Text text = texts.get(i);
            int y = text.y() - scroll;
            if (y + 9 > top && y < bottom) {
                int color = text.color().applyAsInt(colors);
                graphics.text(font, text.text(), text.x(), y, color, shadow);
            }
        }
    }

    private void endContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.disableScissor();
        if (!scrollable()) {
            return;
        }
        int x = scrollBarX();
        int thumbY = scrollBarY();
        boolean hovered = isOverScrollbar(mouseX, mouseY);
        graphics.fill(x, getY(), x + SCROLLBAR_W, getY() + getHeight(), 0xFF000000);
        graphics.fill(
                x, thumbY, x + SCROLLBAR_W, thumbY + scrollerHeight(), hovered ? UiTheme.ON_DARK.textStrong() : UiTheme.ON_DARK.text());
    }

    @Override
    public int scrollbarWidth() {
        return SCROLLBAR_W;
    }

    @Override
    protected int contentHeight() {
        return contentHeight;
    }

    @Override
    public void setScrollAmount(double amount) {
        super.setScrollAmount(amount);
        int scroll = (int) scrollAmount();
        for (Child child : placed) {
            child.widget().setY(child.baseY() - scroll);
        }
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return widgets;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        GuiEventListener focusedBefore = getFocused();
        if (isOverScrollbar(event.x(), event.y()) && scrollable()) {
            jumpToMouse(event.y());
        }
        boolean handled = super.mouseClicked(event, doubleClick);
        // Clicking anything else ends typing.
        if (focusedBefore != null && getFocused() == focusedBefore && !focusedBefore.isMouseOver(event.x(), event.y())) {
            setFocused(null);
        }
        return handled;
    }

    /** Centers the thumb on the mouse, unless it is already on the thumb. */
    private void jumpToMouse(double mouseY) {
        int thumbY = scrollBarY();
        int thumbH = scrollerHeight();
        if (mouseY < thumbY || mouseY >= thumbY + thumbH) {
            double progress = (mouseY - getY() - thumbH / 2.0) / (getHeight() - thumbH);
            setScrollAmount(progress * maxScrollAmount());
        }
    }

    /** Scrolls a widget reached with Tab into view. */
    @Override
    public void setFocused(GuiEventListener listener) {
        super.setFocused(listener);
        if (listener instanceof AbstractWidget widget) {
            int above = getY() - widget.getY();
            int below = widget.getY() + widget.getHeight() - getY() - getHeight();
            if (above > 0) {
                setScrollAmount(scrollAmount() - above);
            } else if (below > 0) {
                setScrollAmount(scrollAmount() + below);
            }
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {}
}
