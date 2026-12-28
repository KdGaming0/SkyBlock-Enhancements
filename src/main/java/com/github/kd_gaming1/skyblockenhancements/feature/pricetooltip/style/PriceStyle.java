package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.KeyAmounts.Key;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.google.gson.annotations.JsonAdapter;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Everything the player can change about the price lines. Never changes itself, so the editor can keep old ones
 * for Undo. Saved as JSON: anything missing or unknown there is null here, and becomes its default.
 *
 * @param keyHint whether a line below the prices says what the keys do. Never null.
 * @param order has every line once
 * @param lines only has the lines with something of their own
 * @param warnPercent how much of its average the lowest BIN has to be for the warning
 * @param burgers how many of McGrubber's Burgers the player has eaten, which make the Motes Grubber pay more
 */
public record PriceStyle(
        Look look,
        NumberLook numbers,
        KeyAmounts amounts,
        Boolean keyHint,
        Extra best,
        Extra warning,
        int warnPercent,
        int burgers,
        List<PriceLine> order,
        @JsonAdapter(LinesReader.class) Map<PriceLine, LineStyle> lines) {

    public static final int MIN_WARN_PERCENT = 110;
    public static final int MAX_WARN_PERCENT = 500;
    public static final int MAX_BURGERS = 5;
    public static final int MAX_TEXT = 32;
    /** What each burger adds, compared to the price without any. */
    private static final double BURGER_BONUS = 0.05;

    /** When a line is shown. */
    public enum Show {
        ALWAYS(Key.NORMAL, Key.SHIFT, Key.CTRL),
        ON_SHIFT(Key.SHIFT, Key.CTRL),
        WITHOUT_SHIFT(Key.NORMAL, Key.CTRL),
        NEVER;

        /** The ones whose {@link KeyAmounts} a line can show. Ctrl can be held together with Shift. */
        public final Set<Key> keys;

        Show(Key... keys) {
            this.keys = Set.of(keys);
        }

        public boolean isShown(boolean shiftDown) {
            return switch (this) {
                case ALWAYS -> true;
                case ON_SHIFT -> shiftDown;
                case WITHOUT_SHIFT -> !shiftDown;
                case NEVER -> false;
            };
        }
    }

    /** A text that can be switched off. {@code text} is empty for the default one. */
    public record Extra(boolean on, String text, TextLook look) {

        public Extra {
            text = clean(text);
        }

        private static Extra orDefault(Extra extra, boolean on, TextLook look) {
            if (extra == null) {
                return new Extra(on, "", look);
            }
            return extra.look() != null ? extra : extra.withLook(look);
        }

        /** Without formatting codes and line breaks, which would show as broken text. Never null. */
        private static String clean(String text) {
            if (text == null || text.isEmpty()) {
                return "";
            }
            return text.codePoints()
                    .filter(c -> c != '§' && !Character.isISOControl(c))
                    .limit(MAX_TEXT)
                    .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                    .toString();
        }

        public Extra withOn(boolean on) {
            return new Extra(on, text, look);
        }

        public Extra withText(String text) {
            return new Extra(on, text, look);
        }

        public Extra withLook(TextLook look) {
            return new Extra(on, text, look);
        }
    }

    /**
     * What a ready-made look sets for all lines.
     *
     * @param symbol before every line, or empty
     * @param afterLabel between the label and the price, or empty
     * @param unit after every price, or empty
     * @param labelsByKind uses {@code sourceColors} for the labels instead of the color of {@code label}
     */
    public record Look(
            TextLook label,
            TextLook price,
            TextLook total,
            boolean columns,
            String symbol,
            String afterLabel,
            String unit,
            Extra heading,
            boolean spaceAbove,
            boolean labelsByKind,
            LabelColors sourceColors) {

        public Look {
            label = label != null ? label : TextLook.of(0xFFFFFF);
            price = price != null ? price : TextLook.of(GOLD);
            total = total != null ? total : TextLook.of(GRAY);
            symbol = Extra.clean(symbol);
            afterLabel = afterLabel != null ? Extra.clean(afterLabel) : ":";
            unit = Extra.clean(unit);
            sourceColors = sourceColors != null ? sourceColors : LabelColors.DEFAULT;
            heading = Extra.orDefault(heading, false, new TextLook(GOLD, true, false, false, false));
        }

        public Look withLabel(TextLook label) {
            return new Look(
                    label, price, total, columns, symbol, afterLabel, unit, heading, spaceAbove, labelsByKind,
                    sourceColors);
        }

        public Look withLabelsByKind(boolean labelsByKind) {
            return new Look(
                    label, price, total, columns, symbol, afterLabel, unit, heading, spaceAbove, labelsByKind,
                    sourceColors);
        }

        public Look withSourceColors(LabelColors sourceColors) {
            return new Look(
                    label, price, total, columns, symbol, afterLabel, unit, heading, spaceAbove, labelsByKind,
                    sourceColors);
        }

        public Look withPrice(TextLook price) {
            return new Look(
                    label, price, total, columns, symbol, afterLabel, unit, heading, spaceAbove, labelsByKind,
                    sourceColors);
        }

        public Look withTotal(TextLook total) {
            return new Look(
                    label, price, total, columns, symbol, afterLabel, unit, heading, spaceAbove, labelsByKind,
                    sourceColors);
        }

        public Look withColumns(boolean columns) {
            return new Look(
                    label, price, total, columns, symbol, afterLabel, unit, heading, spaceAbove, labelsByKind,
                    sourceColors);
        }

        public Look withSymbol(String symbol) {
            return new Look(
                    label, price, total, columns, symbol, afterLabel, unit, heading, spaceAbove, labelsByKind,
                    sourceColors);
        }

        public Look withAfterLabel(String afterLabel) {
            return new Look(
                    label, price, total, columns, symbol, afterLabel, unit, heading, spaceAbove, labelsByKind,
                    sourceColors);
        }

        public Look withUnit(String unit) {
            return new Look(
                    label, price, total, columns, symbol, afterLabel, unit, heading, spaceAbove, labelsByKind,
                    sourceColors);
        }

        public Look withHeading(Extra heading) {
            return new Look(
                    label, price, total, columns, symbol, afterLabel, unit, heading, spaceAbove, labelsByKind,
                    sourceColors);
        }

        public Look withSpaceAbove(boolean spaceAbove) {
            return new Look(
                    label, price, total, columns, symbol, afterLabel, unit, heading, spaceAbove, labelsByKind,
                    sourceColors);
        }
    }

    /**
     * What one line has of its own. All but {@code show} are the same as for all lines while they are null.
     *
     * @param name empty for the default one
     */
    public record LineStyle(
            Show show, String name, TextLook label, TextLook price, TextLook total, KeyAmounts amounts) {

        public LineStyle {
            name = Extra.clean(name);
        }

        public LineStyle withShow(Show show) {
            return new LineStyle(show, name, label, price, total, amounts);
        }

        public LineStyle withName(String name) {
            return new LineStyle(show, name, label, price, total, amounts);
        }

        public LineStyle withLabel(TextLook label) {
            return new LineStyle(show, name, label, price, total, amounts);
        }

        public LineStyle withPrice(TextLook price) {
            return new LineStyle(show, name, label, price, total, amounts);
        }

        public LineStyle withTotal(TextLook total) {
            return new LineStyle(show, name, label, price, total, amounts);
        }

        public LineStyle withAmounts(KeyAmounts amounts) {
            return new LineStyle(show, name, label, price, total, amounts);
        }

        public boolean hasOwnLook() {
            return label != null || price != null || total != null;
        }

        public LineStyle withoutOwnLook() {
            return new LineStyle(show, name, null, null, null, amounts);
        }
    }

    /**
     * Leaves out lines from newer versions of the mod. Gson would read each of their names as null, and refuses
     * the whole file if there are two.
     */
    private static final class LinesReader implements JsonDeserializer<Map<PriceLine, LineStyle>> {
        @Override
        public Map<PriceLine, LineStyle> deserialize(JsonElement json, Type type, JsonDeserializationContext context) {
            Map<PriceLine, LineStyle> lines = new EnumMap<>(PriceLine.class);
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                PriceLine line = context.deserialize(new JsonPrimitive(entry.getKey()), PriceLine.class);
                if (line != null) {
                    lines.put(line, context.deserialize(entry.getValue(), LineStyle.class));
                }
            }
            return lines;
        }
    }

    public static final int GOLD = 0xFFAA00;
    public static final int YELLOW = 0xFFFF55;
    public static final int GRAY = 0xAAAAAA;
    private static final int GREEN = 0x55FF55;
    private static final int RED = 0xFF5555;
    private static final int DEFAULT_WARN_PERCENT = 150;

    public static final PriceStyle DEFAULT = new PriceStyle(
            PriceLookPreset.COLOR.look(), NumberLook.DEFAULT, KeyAmounts.DEFAULT, true, null, null, 0, 0, List.of(), Map.of());

    public PriceStyle {
        look = look != null ? look : PriceLookPreset.COLOR.look();
        numbers = numbers != null ? numbers : NumberLook.DEFAULT;
        amounts = amounts != null ? amounts : KeyAmounts.DEFAULT;
        keyHint = keyHint != null ? keyHint : true;
        best = Extra.orDefault(best, true, TextLook.of(GREEN));
        warning = Extra.orDefault(warning, true, TextLook.of(RED));
        warnPercent = warnPercent == 0
                ? DEFAULT_WARN_PERCENT
                : Math.clamp(warnPercent, MIN_WARN_PERCENT, MAX_WARN_PERCENT);
        burgers = Math.clamp(burgers, 0, MAX_BURGERS);
        order = completeOrder(order);
        lines = completeLines(lines);
    }

    /** Lines from newer versions of the mod are null here. Lines that are new to the saved style go to the end. */
    private static List<PriceLine> completeOrder(List<PriceLine> order) {
        Set<PriceLine> complete = new LinkedHashSet<>(order != null ? order : List.of());
        complete.remove(null);
        for (PriceLine line : PriceLine.ALL) {
            complete.add(line);
        }
        return List.copyOf(complete);
    }

    private static Map<PriceLine, LineStyle> completeLines(Map<PriceLine, LineStyle> lines) {
        Map<PriceLine, LineStyle> complete = new EnumMap<>(PriceLine.class);
        if (lines != null) {
            lines.forEach((line, style) -> {
                if (style == null) {
                    return;
                }
                LineStyle known = style.show() != null ? style : style.withShow(line.defaultShow);
                if (!known.equals(defaultOf(line))) {
                    complete.put(line, known);
                }
            });
        }
        return Map.copyOf(complete);
    }

    private static LineStyle defaultOf(PriceLine line) {
        return line.defaultStyle;
    }

    // ── Asking ─────────────────────────────────────────────────────────────────

    public LineStyle line(PriceLine line) {
        LineStyle own = lines.get(line);
        return own != null ? own : defaultOf(line);
    }

    public TextLook labelOf(PriceLine line) {
        TextLook own = line(line).label();
        return own != null ? own : sharedLabelOf(line);
    }

    /** The one it has without its own. */
    private TextLook sharedLabelOf(PriceLine line) {
        return look.labelsByKind() ? look.label().withColor(look.sourceColors().of(line.source)) : look.label();
    }

    public TextLook priceOf(PriceLine line) {
        TextLook own = line(line).price();
        return own != null ? own : look.price();
    }

    public TextLook totalOf(PriceLine line) {
        TextLook own = line(line).total();
        return own != null ? own : look.total();
    }

    public KeyAmounts amountsOf(PriceLine line) {
        KeyAmounts own = line(line).amounts();
        return own != null ? own : amounts;
    }

    /** Whether the age line can ever be shown, so tooltips know whether to refresh every minute. */
    public boolean showsAge() {
        return line(PriceLine.AGE).show() != Show.NEVER;
    }

    /** Whether any line that is ever shown needs this list. */
    public boolean uses(PriceLine.Source source) {
        for (int i = 0, size = order.size(); i < size; i++) {
            PriceLine line = order.get(i);
            if (line.needs(source) && line(line).show() != Show.NEVER) {
                return true;
            }
        }
        return false;
    }

    /** What the price in Motes without any burgers has to be multiplied by. */
    public double motesMultiplier() {
        return 1 + burgers * BURGER_BONUS;
    }

    // ── Changing ───────────────────────────────────────────────────────────────

    public PriceStyle withLook(Look look) {
        return new PriceStyle(look, numbers, amounts, keyHint, best, warning, warnPercent, burgers, order, lines);
    }

    public PriceStyle withNumbers(NumberLook numbers) {
        return new PriceStyle(look, numbers, amounts, keyHint, best, warning, warnPercent, burgers, order, lines);
    }

    public PriceStyle withAmounts(KeyAmounts amounts) {
        return new PriceStyle(look, numbers, amounts, keyHint, best, warning, warnPercent, burgers, order, lines);
    }

    public PriceStyle withKeyHint(boolean keyHint) {
        return new PriceStyle(look, numbers, amounts, keyHint, best, warning, warnPercent, burgers, order, lines);
    }

    public PriceStyle withBest(Extra best) {
        return new PriceStyle(look, numbers, amounts, keyHint, best, warning, warnPercent, burgers, order, lines);
    }

    public PriceStyle withWarning(Extra warning) {
        return new PriceStyle(look, numbers, amounts, keyHint, best, warning, warnPercent, burgers, order, lines);
    }

    public PriceStyle withWarnPercent(int warnPercent) {
        return new PriceStyle(look, numbers, amounts, keyHint, best, warning, warnPercent, burgers, order, lines);
    }

    public PriceStyle withBurgers(int burgers) {
        return new PriceStyle(look, numbers, amounts, keyHint, best, warning, warnPercent, burgers, order, lines);
    }

    /** Whatever is the same as for all lines after the change is no longer the line's own, so it follows them again. */
    public PriceStyle withLine(PriceLine line, UnaryOperator<LineStyle> change) {
        Map<PriceLine, LineStyle> changed = new EnumMap<>(PriceLine.class);
        changed.putAll(lines);
        changed.put(line, withoutShared(line, change.apply(line(line))));
        return withLines(changed);
    }

    private PriceStyle withLines(Map<PriceLine, LineStyle> lines) {
        return new PriceStyle(look, numbers, amounts, keyHint, best, warning, warnPercent, burgers, order, lines);
    }

    private LineStyle withoutShared(PriceLine line, LineStyle own) {
        return new LineStyle(
                own.show(),
                own.name(),
                unlessSame(own.label(), sharedLabelOf(line)),
                unlessSame(own.price(), look.price()),
                unlessSame(own.total(), look.total()),
                unlessSame(own.amounts(), amounts));
    }

    private static <T> T unlessSame(T own, T shared) {
        return shared.equals(own) ? null : own;
    }

    /** Gives every line the colors and formatting of this one, also those that have their own. */
    public PriceStyle withLookOfLine(PriceLine line) {
        LineStyle own = line(line);
        Look changed = look;
        if (own.label() != null) {
            changed = changed.withLabel(own.label()).withLabelsByKind(false);
        }
        return withLook(changed.withPrice(priceOf(line)).withTotal(totalOf(line))).withoutOwnLooks();
    }

    /**
     * Gives every line the amounts of this one, also those that have their own. A line without a price for several
     * items only gives its number format.
     */
    public PriceStyle withAmountsOfLine(PriceLine line) {
        KeyAmounts used = amountsOf(line);
        PriceStyle changed = withAmounts(line.isPrice ? used : used.withCountsOf(amounts));
        for (PriceLine other : PriceLine.values()) {
            KeyAmounts own = line(other).amounts();
            if (own != null) {
                KeyAmounts replaced = line.isPrice ? null : used.withCountsOf(own);
                changed = changed.withLine(other, l -> l.withAmounts(replaced));
            }
        }
        return changed;
    }

    public PriceStyle withoutOwnLooks() {
        Map<PriceLine, LineStyle> changed = new EnumMap<>(PriceLine.class);
        lines.forEach((line, own) -> changed.put(line, withoutShared(line, own.withoutOwnLook())));
        return withLines(changed);
    }

    /** Moves a line to this place in the order, or the closest there is. */
    public PriceStyle withLineAt(PriceLine line, int index) {
        List<PriceLine> changed = new ArrayList<>(order);
        changed.remove(line);
        changed.add(Math.clamp(index, 0, changed.size()), line);
        return new PriceStyle(look, numbers, amounts, keyHint, best, warning, warnPercent, burgers, changed, lines);
    }
}
