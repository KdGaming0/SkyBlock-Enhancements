package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceData;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.Amounts;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.HeldKeys;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.NumberLook;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine.Source;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Extra;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.LineStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Look;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.TextLook;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Writes the price lines for one item, for its tooltip and for the preview of the editor. */
public final class PriceLines {

    /** What the Bazaar keeps of a sale without any upgrades. */
    private static final double BAZAAR_TAX = 0.0125;
    /** The least space between the columns. */
    private static final int COLUMN_GAP = 12;
    private static final int EXAMPLE_STACK = 64;

    private static final Row SPACE_ROW = new Row(null, Component.empty());
    private static final Component SPACE_COMPONENT = Component.literal(" ");
    private static final Component BOLD_SPACE_COMPONENT = Component.literal(" ").withStyle(ChatFormatting.BOLD);
    private static final Style BOLD_STYLE = Style.EMPTY.withBold(true);
    private static final Style HINT_KEY_STYLE = Style.EMPTY.withColor(ChatFormatting.GRAY);
    private static final Style MESSAGE_STYLE = Style.EMPTY.withColor(ChatFormatting.GRAY).withItalic(true);
    private static final Style HINT_STYLE = Style.EMPTY.withColor(ChatFormatting.DARK_GRAY);

    /** {@code line} is null for the heading, messages and the space above. */
    public record Row(PriceLine line, Component text) {}

    /** What the lines depend on besides the item, to know when to build them again. */
    public record State(PriceStyle style, HeldKeys keys, int revision, long minute) {

        public static State of(PriceStyle style, HeldKeys keys, PriceData data, long now) {
            long minute = style.showsAge() ? now / 60_000L : 0L; // The minute is for the age of the prices.
            return new State(style, keys, data.revision(), minute);
        }
    }

    private final PriceInfo info;
    private final PriceStyle style;
    private final HeldKeys keys;
    private final ToIntFunction<Component> textWidth;

    private final String symbolPrefix;
    private final Style sharedPriceStyle;
    private final Style sharedTotalStyle;
    private final Style sharedLabelStyle;
    private final PriceLine bestSaleLine;
    private final long[] countsBuf = new long[3];
    private final long[] countsBeforeBuf = new long[3];

    private Style[] sourceLabelStyles;
    private Style[] sourceSymbolStyles;
    private Style sharedSymbolStyle;

    private PriceLines(
            PriceInfo info, PriceStyle style, HeldKeys keys, ToIntFunction<Component> textWidth) {
        this.info = info;
        this.style = style;
        this.keys = keys;
        this.textWidth = textWidth;
        Look look = style.look();
        this.symbolPrefix = look.symbol().isEmpty() ? null : look.symbol() + " ";
        this.sharedPriceStyle = look.price().toStyle();
        this.sharedTotalStyle = look.total().toStyle();
        this.sharedLabelStyle = look.labelsByKind() ? null : look.label().toStyle();
        this.bestSaleLine = computeBestSale(info, style);
    }

    /** Empty if there is nothing to show. */
    public static List<Row> build(
            PriceInfo info, PriceStyle style, HeldKeys keys, ToIntFunction<Component> textWidth) {
        return build(info, style, keys, List.of(), textWidth);
    }

    /** {@code always} are lines to show even if they are disabled, or hidden with these keys. */
    public static List<Row> build(
            PriceInfo info, PriceStyle style, HeldKeys keys, Collection<PriceLine> always,
            ToIntFunction<Component> textWidth) {
        return new PriceLines(info, style, keys, textWidth).build(always);
    }

    /** Whether the item has a price in any line that is ever shown. */
    public static boolean hasPrice(PriceInfo info, PriceStyle style) {
        List<PriceLine> order = style.order();
        for (int i = 0, size = order.size(); i < size; i++) {
            PriceLine line = order.get(i);
            if (line.isPrice && info.has(line) && style.line(line).show() != Show.NEVER) {
                return true;
            }
        }
        return false;
    }

    /** Adds that the prices are on their way. {@code rows} can be empty, or have lines that are not prices. */
    public static List<Row> withLoading(List<Row> rows) {
        return withMessages(rows, List.of(message("loading", "Loading prices…")));
    }

    /** Adds which servers the prices could not be downloaded from, if there are any. */
    public static List<Row> withUnavailable(List<Row> rows, List<String> servers) {
        if (servers.isEmpty()) {
            return rows;
        }
        List<Row> messages = new ArrayList<>(servers.size() + 1);
        messages.add(message("unavailable", "Prices could not be loaded from:"));
        for (String server : servers) {
            messages.add(new Row(null, Component.literal(server).withStyle(MESSAGE_STYLE)));
        }
        return withMessages(rows, messages);
    }

    private static List<Row> withMessages(List<Row> rows, List<Row> messages) {
        List<Row> all = new ArrayList<>(rows.isEmpty() ? List.of(SPACE_ROW) : rows);
        all.addAll(messages);
        return List.copyOf(all);
    }

    private List<Row> build(Collection<PriceLine> always) {
        List<PriceLine> shown = linesWith(keys.shift(), always);
        int count = shown.size();
        if (count == 0) {
            return List.of();
        }
        boolean hasBazaar = false;
        boolean hasBin = false;
        for (int i = 0; i < count; i++) {
            Source src = shown.get(i).source;
            if (src == Source.BAZAAR) {
                hasBazaar = true;
            } else if (src == Source.BINS) {
                hasBin = true;
            }
        }

        boolean columns = style.look().columns();
        MutableComponent[] labels = new MutableComponent[count];
        MutableComponent[] values = new MutableComponent[count];
        int[] labelWidths = columns ? new int[count] : null;
        int[] valueWidths = columns ? new int[count] : null;
        int colWidth = 0;

        for (int i = 0; i < count; i++) {
            PriceLine line = shown.get(i);
            MutableComponent lbl = label(line);
            MutableComponent val = value(line, hasBazaar, hasBin);
            labels[i] = lbl;
            values[i] = val;
            if (columns) {
                int lw = textWidth.applyAsInt(lbl);
                int vw = textWidth.applyAsInt(val);
                labelWidths[i] = lw;
                valueWidths[i] = vw;
                int totalW = lw + COLUMN_GAP + vw;
                if (totalW > colWidth) {
                    colWidth = totalW;
                }
            }
        }

        List<Row> rows = new ArrayList<>(count + 3);
        if (style.look().spaceAbove()) {
            rows.add(SPACE_ROW);
        }
        Extra heading = style.look().heading();
        if (heading.on()) {
            rows.add(new Row(null, extra(heading, "heading", "Prices")));
        }

        if (columns) {
            int normalW = Math.max(1, textWidth.applyAsInt(SPACE_COMPONENT));
            int boldExtra = textWidth.applyAsInt(BOLD_SPACE_COMPONENT) - normalW;
            for (int i = 0; i < count; i++) {
                int gapW = colWidth - labelWidths[i] - valueWidths[i];
                MutableComponent joined = Component.empty()
                        .append(labels[i])
                        .append(gap(gapW, normalW, boldExtra))
                        .append(values[i]);
                rows.add(new Row(shown.get(i), joined));
            }
        } else {
            for (int i = 0; i < count; i++) {
                MutableComponent joined = Component.empty().append(labels[i]).append(" ").append(values[i]);
                rows.add(new Row(shown.get(i), joined));
            }
        }

        if (style.keyHint() && keys.equals(HeldKeys.NONE)) {
            Component hint = keyHint(shown, always);
            if (hint != null) {
                rows.add(new Row(null, hint));
            }
        }
        if ((hasBazaar && info.bazaarAge().outdated()) || (hasBin && info.binAge().outdated())) {
            rows.add(message("outdated", "⚠ Prices may be outdated"));
        }
        return List.copyOf(rows);
    }

    private List<PriceLine> linesWith(boolean shiftDown, Collection<PriceLine> always) {
        List<PriceLine> order = style.order();
        int orderSize = order.size();
        boolean hasAlways = !always.isEmpty();
        List<PriceLine> shown = new ArrayList<>(orderSize);
        boolean hasNextStar = false;
        boolean hasAgeSource = false;
        int allStarsIdx = -1;
        int ageIdx = -1;

        for (int i = 0; i < orderSize; i++) {
            PriceLine line = order.get(i);
            if (!info.has(line)) {
                continue;
            }
            if (!style.line(line).show().isShown(shiftDown) && (!hasAlways || !always.contains(line))) {
                continue;
            }
            if (line == PriceLine.NEXT_STAR) {
                hasNextStar = true;
            } else if (line == PriceLine.ALL_STARS) {
                allStarsIdx = shown.size();
            } else if (line == PriceLine.AGE) {
                ageIdx = shown.size();
            }
            if (line.source == Source.BAZAAR || line.source == Source.BINS) {
                hasAgeSource = true;
            }
            shown.add(line);
        }

        boolean dropAllStars = allStarsIdx >= 0 && hasNextStar && info.stars().left() == 1;
        boolean dropAge = ageIdx >= 0 && !hasAgeSource;
        if (dropAllStars && dropAge) {
            if (allStarsIdx > ageIdx) {
                shown.remove(allStarsIdx);
                shown.remove(ageIdx);
            } else {
                shown.remove(ageIdx);
                shown.remove(allStarsIdx);
            }
        } else if (dropAllStars) {
            shown.remove(allStarsIdx);
        } else if (dropAge) {
            shown.remove(ageIdx);
        }
        return shown;
    }

    // ── Key hint ───────────────────────────────────────────────────────────────

    /** Says what the keys add for this item, or null if they add nothing. */
    private Component keyHint(List<PriceLine> shown, Collection<PriceLine> always) {
        List<PriceLine> normal = always.isEmpty() ? shown : linesWith(false, List.of());
        Component shift = shiftAddsLine()
                ? text("hint.more", "more")
                : changeWithShift(normal);
        Component ctrl = changeWith(HeldKeys.CTRL, normal);
        if (ctrl != null && ctrl.equals(shift)) {
            ctrl = null; // One key is enough for the same thing.
        }
        if (shift == null && ctrl == null) {
            return null;
        }
        MutableComponent hint;
        if (shift != null && ctrl != null) {
            MutableComponent shiftKey = text("hint.shift", "Shift").withStyle(HINT_KEY_STYLE);
            MutableComponent ctrlKey = text("hint.ctrl", "Ctrl").withStyle(HINT_KEY_STYLE);
            hint = text("hint.two", "Hold %s for %s, %s for %s", shiftKey, shift, ctrlKey, ctrl);
        } else if (shift != null) {
            MutableComponent shiftKey = text("hint.shift", "Shift").withStyle(HINT_KEY_STYLE);
            hint = text("hint.one", "Hold %s for %s", shiftKey, shift);
        } else {
            MutableComponent ctrlKey = text("hint.ctrl", "Ctrl").withStyle(HINT_KEY_STYLE);
            hint = text("hint.one", "Hold %s for %s", ctrlKey, ctrl);
        }
        return hint.withStyle(HINT_STYLE);
    }

    /** Whether holding Shift reveals at least one line that is not shown normally (zero allocation). */
    private boolean shiftAddsLine() {
        List<PriceLine> order = style.order();
        boolean hasShiftAgeSource = false;
        boolean shiftAgeCandidate = false;
        boolean shiftNextStar = false;
        boolean shiftAllStarsNew = false;
        for (int i = 0, size = order.size(); i < size; i++) {
            PriceLine line = order.get(i);
            if (!info.has(line)) {
                continue;
            }
            Show show = style.line(line).show();
            if (!show.isShown(true)) {
                continue;
            }
            if (line.source == Source.BAZAAR || line.source == Source.BINS) {
                hasShiftAgeSource = true;
            }
            if (line == PriceLine.NEXT_STAR) {
                shiftNextStar = true;
            }
            if (show == Show.ON_SHIFT) {
                if (line == PriceLine.AGE) {
                    shiftAgeCandidate = true;
                } else if (line == PriceLine.ALL_STARS && info.stars().left() == 1) {
                    shiftAllStarsNew = true;
                } else {
                    return true;
                }
            } else if (line == PriceLine.ALL_STARS
                    && show == Show.ALWAYS
                    && info.stars().left() == 1
                    && info.has(PriceLine.NEXT_STAR)
                    && style.line(PriceLine.NEXT_STAR).show() == Show.WITHOUT_SHIFT) {
                // ALL_STARS was suppressed normally by a WITHOUT_SHIFT NEXT_STAR, so Shift reveals it.
                return true;
            }
        }
        if (shiftAllStarsNew && !shiftNextStar) {
            return true;
        }
        return shiftAgeCandidate && hasShiftAgeSource;
    }

    /** Checks what Shift changes on lines that stay visible when Shift is held (i.e. {@link Show#ALWAYS}). */
    private Component changeWithShift(List<PriceLine> normal) {
        for (int i = 0, size = normal.size(); i < size; i++) {
            PriceLine line = normal.get(i);
            if (line.isPrice && style.line(line).show() == Show.ALWAYS) {
                Component change = changeWith(HeldKeys.SHIFT, line);
                if (change != null) {
                    return change;
                }
            }
        }
        return null;
    }

    /** What holding a key adds to the prices in these lines, or null if it only leaves something out. */
    private Component changeWith(HeldKeys held, List<PriceLine> lines) {
        for (int i = 0, size = lines.size(); i < size; i++) {
            PriceLine line = lines.get(i);
            if (line.isPrice) {
                Component change = changeWith(held, line);
                if (change != null) {
                    return change;
                }
            }
        }
        return null;
    }

    private Component changeWith(HeldKeys held, PriceLine line) {
        Amounts before = style.amountsOf(line).at(HeldKeys.NONE);
        Amounts after = style.amountsOf(line).at(held);
        if (before.equals(after)) {
            return null;
        }
        long amount = info.amount();
        long fullStack = info.fullStack();
        int beforeLen = before.fillCounts(amount, fullStack, countsBeforeBuf);
        int afterLen = after.fillCounts(amount, fullStack, countsBuf);
        for (int i = 0; i < afterLen; i++) {
            long count = countsBuf[i];
            if (!containsCount(countsBeforeBuf, beforeLen, count)) {
                return Component.literal(times(count));
            }
        }
        if (before.fullNumbers() != after.fullNumbers()) {
            NumberLook numbers = style.numbers();
            double each = priceOfOne(line);
            for (int i = 0; i < afterLen; i++) {
                double price = each * countsBuf[i];
                if (!numbers.format(price, before.fullNumbers()).equals(numbers.format(price, after.fullNumbers()))) {
                    return after.fullNumbers()
                            ? text("hint.full_numbers", "full numbers")
                            : text("hint.short_numbers", "short numbers");
                }
            }
        }
        return null;
    }

    private static boolean containsCount(long[] counts, int len, long target) {
        for (int i = 0; i < len; i++) {
            if (counts[i] == target) {
                return true;
            }
        }
        return false;
    }

    // ── Columns ────────────────────────────────────────────────────────────────

    /**
     * Spaces of this width. A bold space is one pixel wider than a normal one, so together they can be exact. A
     * tooltip of plain text also works with other mods that change tooltips, unlike one with parts of its own.
     */
    private static Component gap(int width, int normalW, int extra) {
        int count = width / normalW;
        int boldCount = extra > 0 ? Math.min(count, width % normalW / extra) : 0;
        int normalCount = count - boldCount;
        if (boldCount == 0) {
            return Component.literal(" ".repeat(normalCount));
        }
        MutableComponent out = Component.empty();
        if (normalCount > 0) {
            out.append(Component.literal(" ".repeat(normalCount)));
        }
        return out.append(Component.literal(" ".repeat(boldCount)).withStyle(BOLD_STYLE));
    }

    // ── Labels and values ──────────────────────────────────────────────────────

    private Style labelStyleOf(PriceLine line, LineStyle own) {
        TextLook custom = own.label();
        if (custom != null) {
            return custom.toStyle();
        }
        if (sharedLabelStyle != null) {
            return sharedLabelStyle;
        }
        if (sourceLabelStyles == null) {
            sourceLabelStyles = new Style[Source.values().length];
        }
        int ord = line.source.ordinal();
        Style cached = sourceLabelStyles[ord];
        if (cached == null) {
            cached = style.labelOf(line).toStyle();
            sourceLabelStyles[ord] = cached;
        }
        return cached;
    }

    private Style symbolStyleOf(PriceLine line, LineStyle own) {
        TextLook custom = own.label();
        if (custom != null) {
            return TextLook.of(custom.color()).toStyle();
        }
        if (sharedLabelStyle != null) {
            if (sharedSymbolStyle == null) {
                sharedSymbolStyle = TextLook.of(style.look().label().color()).toStyle();
            }
            return sharedSymbolStyle;
        }
        if (sourceSymbolStyles == null) {
            sourceSymbolStyles = new Style[Source.values().length];
        }
        int ord = line.source.ordinal();
        Style cached = sourceSymbolStyles[ord];
        if (cached == null) {
            cached = TextLook.of(style.labelOf(line).color()).toStyle();
            sourceSymbolStyles[ord] = cached;
        }
        return cached;
    }

    private Style priceStyleOf(LineStyle own) {
        return own.price() != null ? own.price().toStyle() : sharedPriceStyle;
    }

    private Style totalStyleOf(LineStyle own) {
        return own.total() != null ? own.total().toStyle() : sharedTotalStyle;
    }

    private MutableComponent label(PriceLine line) {
        Look look = style.look();
        LineStyle own = style.line(line);
        Style labelStyle = labelStyleOf(line, own);
        String name = own.name();
        MutableComponent text = !name.isEmpty()
                ? Component.literal(name)
                : line == PriceLine.LOWEST_BIN && info.pet()
                        ? text("lowest_bin_any_level", "Lowest BIN (any level)")
                        : line.title().copy();
        if (!look.afterLabel().isEmpty()) {
            text.append(look.afterLabel());
        }
        text.withStyle(labelStyle);
        if (symbolPrefix == null) {
            return text;
        }
        return Component.empty()
                .append(Component.literal(symbolPrefix).withStyle(symbolStyleOf(line, own)))
                .append(text);
    }

    private MutableComponent value(PriceLine line, boolean hasBazaar, boolean hasBin) {
        LineStyle own = style.line(line);
        Amounts amounts = (own.amounts() != null ? own.amounts() : style.amounts()).at(keys);
        boolean full = amounts.fullNumbers();
        NumberLook numLook = style.numbers();
        Style priceStyle = priceStyleOf(own);
        String unit = style.look().unit();
        return switch (line) {
            case SPREAD -> {
                double spread = info.bazaar().buy() - info.bazaar().sell();
                double percent = Math.round(spread / info.bazaar().sell() * 1_000) / 10.0;
                yield Component.empty()
                        .append(Component.literal(numLook.format(spread, full) + unit).withStyle(priceStyle))
                        .append(Component.literal(" (" + numLook.format(percent, full) + "%)").withStyle(totalStyleOf(own)));
            }
            case VOLUME -> text(
                    "volume_value", "%s bought, %s sold",
                    numLook.format(info.bazaar().boughtWeekly(), full),
                    numLook.format(info.bazaar().soldWeekly(), full)).withStyle(priceStyle);
            case TREND -> trend(numLook, full).withStyle(priceStyle);
            case NEXT_STAR -> Component.literal(numLook.format(info.stars().next(), full) + unit).withStyle(priceStyle);
            case ALL_STARS -> Component.empty()
                    .append(Component.literal(numLook.format(info.stars().all(), full) + unit).withStyle(priceStyle))
                    .append(Component.literal(" (")
                            .append(text("stars_left", "%s left", info.stars().left()))
                            .append(")")
                            .withStyle(totalStyleOf(own)));
            case AGE -> {
                long minutes = 0;
                if (hasBazaar) {
                    minutes = info.bazaarAge().minutes();
                }
                if (hasBin) {
                    minutes = Math.max(minutes, info.binAge().minutes());
                }
                yield (minutes == 0
                        ? text("age_now", "just now")
                        : text("age_minutes", "%s min ago", minutes)).withStyle(priceStyle);
            }
            default -> price(line, own, amounts, numLook, full, priceStyle, unit);
        };
    }

    /** How the average of the last week compares to the one of the last month. */
    private static MutableComponent trend(NumberLook numLook, boolean full, PriceInfo info) {
        double change = (info.bin().average7d() / info.bin().average30d() - 1) * 100;
        if (Math.abs(change) < 1) {
            return text("trend_steady", "steady");
        }
        return Component.literal((change > 0 ? "▲ " : "▼ ") + numLook.format(Math.round(Math.abs(change)), full) + "%");
    }

    private MutableComponent trend(NumberLook numLook, boolean full) {
        return trend(numLook, full, info);
    }

    private MutableComponent price(
            PriceLine line, LineStyle own, Amounts amounts, NumberLook numLook, boolean full,
            Style priceStyle, String unit) {
        if (line == PriceLine.MOTES_SELL) {
            unit = " " + text("motes", "Motes").getString();
        }
        double each = priceOfOne(line);
        int countLen = amounts.fillCounts(info.amount(), info.fullStack(), countsBuf);
        MutableComponent value = Component.empty()
                .append(Component.literal(numLook.format(each * countsBuf[0], full) + unit).withStyle(priceStyle));
        String inBrackets = inBrackets(numLook, full, each, countsBuf, countLen);
        if (!inBrackets.isEmpty()) {
            value.append(Component.literal(inBrackets).withStyle(totalStyleOf(own)));
        }
        if (line == bestSaleLine) {
            value.append(" ").append(extra(style.best(), "best", "← best"));
        }
        if (line == PriceLine.LOWEST_BIN && isHigh()) {
            value.append(" ").append(extra(style.warning(), "warning", "⚠ above usual"));
        }
        return value;
    }

    /** What follows the main price, or empty. */
    private static String inBrackets(NumberLook numbers, boolean full, double each, long[] counts, int len) {
        long first = counts[0];
        if (first <= 1 && len == 1) {
            return "";
        }
        StringBuilder sb = new StringBuilder(32);
        sb.append(" (");
        boolean needComma = false;
        if (first > 1) {
            sb.append('x').append(numbers.formatCount(first));
            needComma = true;
        }
        for (int i = 1; i < len; i++) {
            if (needComma) {
                sb.append(", ");
            }
            long c = counts[i];
            sb.append('x').append(numbers.formatCount(c)).append(": ").append(numbers.format(each * c, full));
            needComma = true;
        }
        sb.append(')');
        return sb.toString();
    }

    /** How a price is written with these amounts, without its unit, for the choices in the editor. */
    public static String example(NumberLook numbers, Amounts amounts, double each, long held) {
        long[] buf = new long[3];
        int len = amounts.fillCounts(held, EXAMPLE_STACK, buf);
        return numbers.format(each * buf[0], amounts.fullNumbers())
                + inBrackets(numbers, amounts.fullNumbers(), each, buf, len);
    }

    private double priceOfOne(PriceLine line) {
        return info.priceOf(line) * (line == PriceLine.MOTES_SELL ? style.motesMultiplier() : 1);
    }

    private String times(long count) {
        return "x" + style.numbers().formatCount(count);
    }

    /** Which of the two instant sales pays more, or null if there is nothing to compare. */
    private static PriceLine computeBestSale(PriceInfo info, PriceStyle style) {
        double bazaar = info.priceOf(PriceLine.BAZAAR_SELL) * (1 - BAZAAR_TAX);
        double npc = info.npc();
        boolean comparable = style.best().on()
                && bazaar > 0
                && npc > 0
                && style.line(PriceLine.BAZAAR_SELL).show() != Show.NEVER
                && style.line(PriceLine.NPC_SELL).show() != Show.NEVER;
        if (!comparable) {
            return null;
        }
        return bazaar > npc ? PriceLine.BAZAAR_SELL : PriceLine.NPC_SELL;
    }

    private boolean isHigh() {
        double average = info.bin().average7d();
        return style.warning().on() && average > 0 && info.bin().price() * 100 > average * style.warnPercent();
    }

    // ── Text ───────────────────────────────────────────────────────────────────

    private static MutableComponent extra(Extra extra, String key, String fallback) {
        return extra.look().apply(extra.text().isEmpty() ? text(key, fallback) : Component.literal(extra.text()));
    }

    private static Row message(String key, String fallback) {
        return new Row(null, text(key, fallback).withStyle(MESSAGE_STYLE));
    }

    private static MutableComponent text(String key, String fallback, Object... args) {
        return Component.translatableWithFallback("skyblock_enhancements.price_tooltip." + key, fallback, args);
    }
}
