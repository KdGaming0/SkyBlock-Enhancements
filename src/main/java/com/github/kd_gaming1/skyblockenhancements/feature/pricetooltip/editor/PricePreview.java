package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceLines.Row;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceLines;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceData;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.HeldKeys;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.KeyAmounts.Key;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The tooltip in the middle of the editor, in which the price lines can be clicked. */
final class PricePreview {

    private static final int LINE_H = 10;
    /** How far the frame of a tooltip goes around its text. */
    private static final int FRAME = 4;
    private static final int MARGIN = 6;
    private static final int HINT_H = 20;
    /** From the end of the text to the end of the hint. */
    private static final int HINT_SPACE = FRAME + 4 + HINT_H;
    /** For lines that are disabled, or do not show with Shift as it is now. */
    private static final int FADED = 0x59FFFFFF;
    private static final int CROSSED_OUT = 0xFF8B8B8B;
    private static final int SCROLL_RATE = 2 * LINE_H;
    private static final int SCROLLBAR_W = 2;
    private static final Component HINT = PriceEditorScreen.text("hint");

    private final PriceEditorSession session;
    private final PriceData data;
    private final HeldItem held;
    private PreviewItem shown = PriceExample.ALL_LINES;
    /** Whether the buttons for them are on. */
    private boolean shiftOn;
    private boolean ctrlOn;

    private int areaX;
    private int areaY;
    private int areaW;
    private int areaH;
    private boolean pricesOnly;

    private List<Row> rows = List.of();
    private int x;
    private int y;
    private int w;
    /** How far it is moved up, for when it does not fit. */
    private int scroll;
    /** The line to scroll to in the next frame, or null. */
    private PriceLine reveal;

    /** What {@link #rows} were made from. Null to make them again. */
    private PriceLines.State rowsState;
    private PreviewItem rowsItem;
    private int heldCheckedRevision = Integer.MIN_VALUE;
    private boolean heldAvailable;

    /** {@code held} is the item in the player's hand, or empty. */
    PricePreview(PriceEditorSession session, PriceData data, ItemStack held, boolean inRift) {
        this.session = session;
        this.data = data;
        this.held = new HeldItem(held, inRift);
    }

    /** {@code pricesOnly} leaves out the rest of the tooltip, for when there is little space. */
    void setArea(int x, int y, int w, int h, boolean pricesOnly) {
        areaX = x;
        areaY = y;
        areaW = w;
        areaH = h;
        this.pricesOnly = pricesOnly;
        rowsState = null;
    }

    PreviewItem held() {
        return held;
    }

    /** Whether the held item has a price. It can get one later, when the prices are there. */
    boolean canShowHeld() {
        if (!held.canHavePrices()) {
            return false;
        }
        int rev = data.revision();
        if (rev != heldCheckedRevision) {
            heldCheckedRevision = rev;
            heldAvailable = infoOf(held) != null;
        }
        return heldAvailable;
    }

    boolean isShown(PreviewItem item) {
        return item == shown;
    }

    void show(PreviewItem item) {
        if (item != shown) {
            shown = item;
            scroll = 0;
        }
    }

    /** Whether the shown item has every line, with the hidden ones faded and the disabled ones crossed out. */
    private boolean showsHiddenLines() {
        return shown == PriceExample.ALL_LINES;
    }

    private PriceInfo infoOf(PreviewItem item) {
        return item.info(data, System.currentTimeMillis());
    }

    boolean isShiftOn() {
        return shiftOn;
    }

    void setShiftOn(boolean shiftOn) {
        this.shiftOn = shiftOn;
    }

    boolean isCtrlOn() {
        return ctrlOn;
    }

    void setCtrlOn(boolean ctrlOn) {
        this.ctrlOn = ctrlOn;
    }

    /** Shows the amounts for this key in the preview. {@code keepShift} keeps Shift-only lines visible with Ctrl. */
    void showAmountsKey(Key key, boolean keepShift) {
        shiftOn = key == Key.SHIFT || key == Key.CTRL && keepShift;
        ctrlOn = key == Key.CTRL;
    }

    /** Switches to an item and state of Shift that show this line. */
    void switchToShow(PriceLine line) {
        Show when = session.style().line(line).show();
        switch (when) {
            case ON_SHIFT -> shiftOn = true;
            case WITHOUT_SHIFT -> shiftOn = false;
            case ALWAYS, NEVER -> {}
        }
        PriceInfo info = infoOf(shown);
        if (when == Show.NEVER || info == null || !info.has(line)) {
            show(PriceExample.ALL_LINES);
        }
        reveal = line;
    }

    void scroll(double amount) {
        scroll -= (int) Math.round(amount * SCROLL_RATE); // The next frame keeps it in range.
    }

    /** {@code held} are the keys that are really held. */
    void render(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, boolean canHover, HeldKeys held) {
        HeldKeys keys = HeldKeys.of(shiftOn || held.shift(), ctrlOn || held.ctrl());
        layout(font, keys);
        int h = height();
        int maxScroll = Math.max(0, h + 2 * MARGIN - areaH);
        place(maxScroll);
        graphics.enableScissor(areaX, areaY, areaX + areaW, areaY + areaH);
        TooltipRenderUtil.extractTooltipBackground(graphics, x, y, w, h, null);
        PriceLine hovered = canHover ? lineAt(mouseX, mouseY) : null;
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int rowY = y + i * LINE_H;
            if (row.line() != null && row.line() == hovered) {
                graphics.fill(x - 2, rowY - 1, x + w + 2, rowY + LINE_H - 1, UiTheme.SLOT_HOVER_FILL);
            }
            Show when = row.line() != null ? session.style().line(row.line()).show() : Show.ALWAYS;
            graphics.text(font, row.text(), x, rowY, when.isShown(keys.shift()) ? 0xFFFFFFFF : FADED, true);
            if (when == Show.NEVER) {
                graphics.fill(x, rowY + 4, x + font.width(row.text()), rowY + 5, CROSSED_OUT);
            }
            if (row.line() != null && row.line() == session.selected()) {
                UiDraw.sprite(graphics, PriceEditorScreen.THEME.outlineSelected, x - 4, rowY - 2, w + 8, LINE_H + 2);
            }
        }
        graphics.disableScissor();
        if (maxScroll > 0) {
            int barH = areaH - 2 * MARGIN;
            int thumbH = barH * areaH / (areaH + maxScroll);
            int thumbY = areaY + MARGIN + (barH - thumbH) * scroll / maxScroll;
            int barX = x + w + FRAME + 4;
            graphics.fill(barX, thumbY, barX + SCROLLBAR_W, thumbY + thumbH, UiTheme.ON_DARK.textMuted());
        }
        int hintY = y + h + FRAME + 4;
        if (!pricesOnly && hintY + HINT_H <= areaY + areaH) {
            UiDraw.centeredText(
                    graphics, font, HINT, areaX + MARGIN, hintY, areaW - 2 * MARGIN, HINT_H,
                    UiTheme.ON_DARK.textMuted());
        }
    }

    private void layout(Font font, HeldKeys keys) {
        PriceStyle style = session.style();
        if (held.canHavePrices()) {
            data.refreshIfDue(style);
        }
        PriceLines.State state = PriceLines.State.of(style, keys, data, System.currentTimeMillis());
        if (shown == rowsItem && state.equals(rowsState)) {
            return;
        }
        rowsState = state;
        rowsItem = shown;
        List<Row> all = new ArrayList<>();
        PriceStyle used = pricesOnly ? style.withLook(style.look().withSpaceAbove(false)) : style;
        List<PriceLine> always = showsHiddenLines() ? session.listedLines() : List.of();
        PriceInfo info = infoOf(shown);
        List<Row> prices = info != null ? PriceLines.build(info, used, keys, always, font::width) : List.of();
        if (!pricesOnly) {
            // The hint is below the tooltip, which is in the middle.
            int space = areaH - 2 * HINT_SPACE;
            int maxLines = space / LINE_H - Math.max(1, prices.size());
            List<Component> text = showsHiddenLines()
                    ? textOfExample(keys.shift())
                    : PreviewItem.shorten(shown.text(), maxLines);
            text.forEach(line -> all.add(new Row(null, line)));
        }
        all.addAll(prices);
        if (prices.isEmpty()) {
            all.add(new Row(null, PriceEditorScreen.text("no_lines").copy().withStyle(ChatFormatting.DARK_GRAY)));
        }
        rows = List.copyOf(all);
        w = 0;
        for (Row row : rows) {
            w = Math.max(w, font.width(row.text()));
        }
        x = areaX + Math.max(MARGIN, (areaW - w) / 2);
    }

    /** The name of the example with every line, and which ones are faded. */
    private List<Component> textOfExample(boolean shift) {
        List<Component> text = shown.text();
        Show faded = shift ? Show.WITHOUT_SHIFT : Show.ON_SHIFT;
        if (session.style().order().stream().noneMatch(line -> session.style().line(line).show() == faded)) {
            return text;
        }
        List<Component> explained = new ArrayList<>(text);
        explained.add(PriceEditorScreen.text(shift ? "faded.without_shift" : "faded.on_shift")
                .copy().withStyle(ChatFormatting.GRAY));
        return explained;
    }

    /** In the middle, or scrolled if it does not fit. */
    private void place(int maxScroll) {
        for (int i = 0; reveal != null && i < rows.size(); i++) {
            if (rows.get(i).line() == reveal) {
                int rowTop = i * LINE_H;
                scroll = Math.max(scroll, rowTop + LINE_H + 2 * MARGIN - areaH);
                scroll = Math.min(scroll, rowTop);
            }
        }
        reveal = null;
        scroll = Math.clamp(scroll, 0, maxScroll);
        int top = (areaH - height()) / 2;
        if (!pricesOnly) {
            top = Math.min(top, areaH - height() - HINT_SPACE); // Moves up a bit if that leaves room for the hint.
        }
        y = areaY + Math.max(MARGIN, top) - scroll;
    }

    private int height() {
        return rows.size() * LINE_H - 2;
    }

    /** Null if there is none. */
    PriceLine lineAt(double mouseX, double mouseY) {
        boolean inside = mouseX >= x - FRAME
                && mouseX < x + w + FRAME
                && mouseY >= Math.max(areaY, y - 1)
                && mouseY < areaY + areaH;
        int index = (int) Math.floor((mouseY - y + 1) / LINE_H);
        return inside && index >= 0 && index < rows.size() ? rows.get(index).line() : null;
    }

    boolean isOver(double mouseX, double mouseY) {
        return mouseX >= areaX && mouseX < areaX + areaW && mouseY >= areaY && mouseY < areaY + areaH;
    }
}
