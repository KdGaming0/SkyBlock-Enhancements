package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceData;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo.Age;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.Amounts;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.HeldKeys;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.NumberLook;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine.Source;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Extra;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Look;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.TextLook;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.ToIntFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Writes the price lines for one item, for its tooltip and for the preview of the editor. */
public final class PriceLines {

    /** What the Bazaar keeps of a sale without any upgrades. */
    private static final double BAZAAR_TAX = 0.0125;
    /** The least space between the columns. */
    private static final int COLUMN_GAP = 12;
    private static final int EXAMPLE_STACK = 64;

    /** {@code line} is null for the heading, messages and the space above. */
    public record Row(PriceLine line, Component text) {}

    /** What the lines depend on besides the item, to know when to build them again. */
    public record State(PriceStyle style, HeldKeys keys, int revision, long minute) {

        public static State of(PriceStyle style, HeldKeys keys, PriceData data, long now) {
            return new State(style, keys, data.revision(), now / 60_000); // The minute is for the age of the prices.
        }
    }

    private record Cells(PriceLine line, MutableComponent label, MutableComponent value) {}

    private final PriceInfo info;
    private final PriceStyle style;
    private final HeldKeys keys;
    private final ToIntFunction<Component> textWidth;

    private PriceLines(
            PriceInfo info, PriceStyle style, HeldKeys keys, ToIntFunction<Component> textWidth) {
        this.info = info;
        this.style = style;
        this.keys = keys;
        this.textWidth = textWidth;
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
        return style.order().stream().anyMatch(
                line -> line.isPrice && info.has(line) && style.line(line).show() != Show.NEVER);
    }

    /** Adds that the prices could not be downloaded. {@code rows} can be empty, or have lines that are not prices. */
    public static List<Row> withUnavailable(List<Row> rows) {
        List<Row> all = new ArrayList<>(rows.isEmpty() ? List.of(space()) : rows);
        all.add(message("unavailable", "Prices could not be loaded"));
        return List.copyOf(all);
    }

    private List<Row> build(Collection<PriceLine> always) {
        List<PriceLine> shown = linesWith(keys.shift(), always);
        List<Age> ages = agesOf(shown);
        if (shown.isEmpty()) {
            return List.of();
        }
        List<Cells> cells = shown.stream().map(line -> new Cells(line, label(line), value(line, ages))).toList();

        List<Row> rows = new ArrayList<>(cells.size() + 3);
        if (style.look().spaceAbove()) {
            rows.add(space());
        }
        Extra heading = style.look().heading();
        if (heading.on()) {
            rows.add(new Row(null, extra(heading, "heading", "Prices")));
        }
        int width = style.look().columns() ? columnsWidth(cells) : 0;
        for (Cells line : cells) {
            rows.add(new Row(line.line(), join(line, width)));
        }
        Component hint = style.keyHint() && keys.equals(HeldKeys.NONE) ? keyHint() : null;
        if (hint != null) {
            rows.add(new Row(null, hint));
        }
        if (ages.stream().anyMatch(Age::outdated)) {
            rows.add(message("outdated", "⚠ Prices may be outdated"));
        }
        return List.copyOf(rows);
    }

    private List<PriceLine> linesWith(boolean shiftDown, Collection<PriceLine> always) {
        List<PriceLine> shown = new ArrayList<>(style.order());
        shown.removeIf(line ->
                !info.has(line) || !always.contains(line) && !style.line(line).show().isShown(shiftDown));
        if (shown.contains(PriceLine.NEXT_STAR) && info.stars().left() == 1) {
            shown.remove(PriceLine.ALL_STARS); // It would say the same.
        }
        if (agesOf(shown).isEmpty()) {
            shown.remove(PriceLine.AGE); // NPC prices hardly ever change, so on their own they have no age.
        }
        return shown;
    }

    private List<Age> agesOf(List<PriceLine> shown) {
        List<Age> ages = new ArrayList<>(2);
        if (shown.stream().anyMatch(line -> line.source == Source.BAZAAR)) {
            ages.add(info.bazaarAge());
        }
        if (shown.stream().anyMatch(line -> line.source == Source.BINS)) {
            ages.add(info.binAge());
        }
        return ages;
    }

    // ── Key hint ───────────────────────────────────────────────────────────────

    /** Says what the keys add for this item, or null if they add nothing. */
    private Component keyHint() {
        List<PriceLine> normal = linesWith(false, List.of());
        List<PriceLine> withShift = linesWith(true, List.of());
        Component shift = normal.containsAll(withShift)
                ? changeWith(HeldKeys.SHIFT, withShift)
                : text("hint.more", "more");
        Component ctrl = changeWith(HeldKeys.CTRL, normal);
        if (ctrl != null && ctrl.equals(shift)) {
            ctrl = null; // One key is enough for the same thing.
        }
        MutableComponent shiftKey = text("hint.shift", "Shift").withStyle(ChatFormatting.GRAY);
        MutableComponent ctrlKey = text("hint.ctrl", "Ctrl").withStyle(ChatFormatting.GRAY);
        if (shift == null && ctrl == null) {
            return null;
        }
        MutableComponent hint = shift != null && ctrl != null
                ? text("hint.two", "Hold %s for %s, %s for %s", shiftKey, shift, ctrlKey, ctrl)
                : shift != null
                        ? text("hint.one", "Hold %s for %s", shiftKey, shift)
                        : text("hint.one", "Hold %s for %s", ctrlKey, ctrl);
        return hint.withStyle(ChatFormatting.DARK_GRAY);
    }

    /** What holding a key adds to the prices in these lines, or null if it only leaves something out. */
    private Component changeWith(HeldKeys held, List<PriceLine> lines) {
        for (PriceLine line : lines) {
            Component change = line.isPrice ? changeWith(held, line) : null;
            if (change != null) {
                return change;
            }
        }
        return null;
    }

    private Component changeWith(HeldKeys held, PriceLine line) {
        Amounts before = style.amountsOf(line).at(HeldKeys.NONE);
        Amounts after = style.amountsOf(line).at(held);
        List<Long> countsBefore = before.counts(info.amount(), info.fullStack());
        List<Long> counts = after.counts(info.amount(), info.fullStack());
        for (long count : counts) {
            if (!countsBefore.contains(count)) {
                return Component.literal(times(count));
            }
        }
        NumberLook numbers = style.numbers();
        for (long count : counts) {
            double price = priceOfOne(line) * count;
            if (!numbers.format(price, before.fullNumbers()).equals(numbers.format(price, after.fullNumbers()))) {
                return after.fullNumbers()
                        ? text("hint.full_numbers", "full numbers")
                        : text("hint.short_numbers", "short numbers");
            }
        }
        return null;
    }

    // ── Columns ────────────────────────────────────────────────────────────────

    private int columnsWidth(List<Cells> cells) {
        int width = 0;
        for (Cells line : cells) {
            width = Math.max(
                    width, textWidth.applyAsInt(line.label()) + COLUMN_GAP + textWidth.applyAsInt(line.value()));
        }
        return width;
    }

    /** {@code width} is 0 to put the price right after the label. */
    private Component join(Cells line, int width) {
        MutableComponent text = Component.empty().append(line.label());
        if (width == 0) {
            return text.append(" ").append(line.value());
        }
        int gap = width - textWidth.applyAsInt(line.label()) - textWidth.applyAsInt(line.value());
        return text.append(gap(gap)).append(line.value());
    }

    /**
     * Spaces of this width. A bold space is one pixel wider than a normal one, so together they can be exact. A
     * tooltip of plain text also works with other mods that change tooltips, unlike one with parts of its own.
     */
    private Component gap(int width) {
        Component normal = Component.literal(" ");
        Component bold = Component.literal(" ").withStyle(ChatFormatting.BOLD);
        int normalW = Math.max(1, textWidth.applyAsInt(normal));
        int extra = textWidth.applyAsInt(bold) - normalW;
        int count = width / normalW;
        int boldCount = extra > 0 ? Math.min(count, width % normalW / extra) : 0;
        return Component.empty()
                .append(Component.literal(" ".repeat(count - boldCount)))
                .append(Component.literal(" ".repeat(boldCount)).withStyle(ChatFormatting.BOLD));
    }

    // ── Labels and values ──────────────────────────────────────────────────────

    private MutableComponent label(PriceLine line) {
        Look look = style.look();
        TextLook textLook = style.labelOf(line);
        String name = style.line(line).name();
        MutableComponent label = Component.empty();
        if (!look.symbol().isEmpty()) {
            label.append(TextLook.of(textLook.color()).text(look.symbol() + " "));
        }
        MutableComponent text = !name.isEmpty()
                ? Component.literal(name)
                : line == PriceLine.LOWEST_BIN && info.pet()
                        ? text("lowest_bin_any_level", "Lowest BIN (any level)")
                        : line.title().copy();
        return label.append(textLook.apply(text.append(look.afterLabel())));
    }

    private MutableComponent value(PriceLine line, List<Age> ages) {
        Amounts amounts = style.amountsOf(line).at(keys);
        DoubleFunction<String> numbers = number -> style.numbers().format(number, amounts.fullNumbers());
        TextLook look = style.priceOf(line);
        String unit = style.look().unit();
        return switch (line) {
            case SPREAD -> {
                double spread = info.bazaar().buy() - info.bazaar().sell();
                double percent = Math.round(spread / info.bazaar().sell() * 1_000) / 10.0;
                yield Component.empty()
                        .append(look.text(numbers.apply(spread) + unit))
                        .append(style.totalOf(line).text(" (" + numbers.apply(percent) + "%)"));
            }
            case VOLUME -> look.apply(text(
                    "volume_value", "%s bought, %s sold",
                    numbers.apply(info.bazaar().boughtWeekly()), numbers.apply(info.bazaar().soldWeekly())));
            case TREND -> look.apply(trend(numbers));
            case NEXT_STAR -> look.text(numbers.apply(info.stars().next()) + unit);
            case ALL_STARS -> Component.empty()
                    .append(look.text(numbers.apply(info.stars().all()) + unit))
                    .append(style.totalOf(line).apply(
                            Component.literal(" (").append(text("stars_left", "%s left", info.stars().left())).append(")")));
            case AGE -> {
                long minutes = ages.stream().mapToLong(Age::minutes).max().orElse(0);
                yield look.apply(minutes == 0
                        ? text("age_now", "just now")
                        : text("age_minutes", "%s min ago", minutes));
            }
            default -> price(line, amounts, numbers, look, unit);
        };
    }

    /** How the average of the last week compares to the one of the last month. */
    private MutableComponent trend(DoubleFunction<String> numbers) {
        double change = (info.bin().average7d() / info.bin().average30d() - 1) * 100;
        if (Math.abs(change) < 1) {
            return text("trend_steady", "steady");
        }
        return Component.literal((change > 0 ? "▲ " : "▼ ") + numbers.apply(Math.round(Math.abs(change))) + "%");
    }

    private MutableComponent price(
            PriceLine line, Amounts amounts, DoubleFunction<String> numbers, TextLook look, String unit) {
        if (line == PriceLine.MOTES_SELL) {
            unit = " " + text("motes", "Motes").getString();
        }
        double each = priceOfOne(line);
        List<Long> counts = amounts.counts(info.amount(), info.fullStack());
        MutableComponent value = Component.empty().append(look.text(numbers.apply(each * counts.getFirst()) + unit));
        String inBrackets = inBrackets(style.numbers(), amounts, each, counts);
        if (!inBrackets.isEmpty()) {
            value.append(style.totalOf(line).text(inBrackets));
        }
        if (line == bestSale()) {
            value.append(" ").append(extra(style.best(), "best", "← best"));
        }
        if (line == PriceLine.LOWEST_BIN && isHigh()) {
            value.append(" ").append(extra(style.warning(), "warning", "⚠ above usual"));
        }
        return value;
    }

    /** What follows the main price, or empty. */
    private static String inBrackets(NumberLook numbers, Amounts amounts, double each, List<Long> counts) {
        List<String> parts = new ArrayList<>(3);
        if (counts.getFirst() > 1) {
            parts.add(times(numbers, counts.getFirst()));
        }
        for (long count : counts.subList(1, counts.size())) {
            parts.add(times(numbers, count) + ": " + numbers.format(each * count, amounts.fullNumbers()));
        }
        return parts.isEmpty() ? "" : " (" + String.join(", ", parts) + ")";
    }

    /** How a price is written with these amounts, without its unit, for the choices in the editor. */
    public static String example(NumberLook numbers, Amounts amounts, double each, long held) {
        List<Long> counts = amounts.counts(held, EXAMPLE_STACK);
        return numbers.format(each * counts.getFirst(), amounts.fullNumbers())
                + inBrackets(numbers, amounts, each, counts);
    }

    private double priceOfOne(PriceLine line) {
        return info.priceOf(line) * (line == PriceLine.MOTES_SELL ? style.motesMultiplier() : 1);
    }

    private String times(long count) {
        return times(style.numbers(), count);
    }

    private static String times(NumberLook numbers, long count) {
        return "x" + numbers.formatCount(count);
    }

    /** Which of the two instant sales pays more, or null if there is nothing to compare. */
    private PriceLine bestSale() {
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

    private static Row space() {
        return new Row(null, Component.empty());
    }

    private static Row message(String key, String fallback) {
        return new Row(null, text(key, fallback).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    private static MutableComponent text(String key, String fallback, Object... args) {
        return Component.translatableWithFallback("skyblock_enhancements.price_tooltip." + key, fallback, args);
    }
}
