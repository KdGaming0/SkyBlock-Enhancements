package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceLines;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.Amounts;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.KeyAmounts.Key;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.KeyAmounts;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.LabelColors;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.NumberLook.Letters;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.NumberLook.Separators;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.NumberLook;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLookPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Extra;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.LineStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Look;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyleCode;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.TextLook;
import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.layout.UiScrollArea;
import com.github.kdgaming0.enhancedui.layout.UiSidebar;
import com.github.kdgaming0.enhancedui.popup.UiPopupMenu.Item;
import com.github.kdgaming0.enhancedui.widget.UiButton.Variant;
import com.github.kdgaming0.enhancedui.widget.UiButton;
import com.github.kdgaming0.enhancedui.widget.UiReorderRows;
import com.github.kdgaming0.enhancedui.widget.UiRowContent;
import com.github.kdgaming0.enhancedui.widget.UiSegmentedControl.Segment;
import com.github.kdgaming0.enhancedui.widget.UiStepper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** What the sidebar of {@link PriceEditorScreen} shows: the settings for all lines, or for the selected one. */
final class PriceEditorPanels {

    private static final String LINES = "lines";

    private static final int TOGGLE_W = 15;
    private static final int TOGGLE_GAP = 1;
    /** The toggles for bold, italic, underlined and strikethrough. */
    private static final int TOGGLES_W = 4 * TOGGLE_W + 3 * TOGGLE_GAP;
    /** What the choices for stack prices are shown with. The same as in the preview when the editor opens. */
    private static final PriceInfo EXAMPLE = PriceExample.ALL_LINES.info;
    private static final int PICK_W = 44;
    /** Label widths for cards with longer labels than usual. */
    private static final int NUMBERS_LABEL_W = 60;
    private static final int LINE_TEXT_LABEL_W = 54;
    private static final int DONE_TICKS = 30;

    private static final List<String> SYMBOLS = List.of("", "•", "›", "»", "→", "◆", "▪", "★", "✦", "-");
    private static final List<String> DIVIDERS = List.of("", ":", " -", " =", " »", " →", " |");
    private static final List<String> UNITS = List.of("", " coins", " c", "c", " ⛃");

    private final PriceEditorScreen screen;
    private final PriceEditorSession session;
    private UiSidebar sidebar;
    private UiButton exportButton;
    private UiButton importButton;
    /** How long the button for exporting or importing still says that it worked. */
    private int doneTicks;
    /** Why the last code could not be imported, until the sidebar is built again. Null if it could. */
    private ShareCode.Problem importProblem;

    PriceEditorPanels(PriceEditorScreen screen, PriceEditorSession session) {
        this.screen = screen;
        this.session = session;
    }

    void build(UiScrollArea area) {
        sidebar = new UiSidebar(screen, area);
        exportButton = null;
        importButton = null;
        doneTicks = 0;
        PriceLine selected = session.selected();
        if (selected != null) {
            buildLine(selected);
        } else {
            addLooks();
            addLines();
            addText();
            addLayout();
            addNumbers();
            addAmounts();
            addExtra("best", PriceStyle::best, PriceStyle::withBest, () -> {});
            addExtra("warning", PriceStyle::warning, PriceStyle::withWarning, this::addWarnPercent);
            addExtra("heading", style -> style.look().heading(),
                    (style, heading) -> style.withLook(style.look().withHeading(heading)), () -> {});
        }
        sidebar.finish();
    }

    void tick() {
        if (doneTicks > 0 && --doneTicks == 0) {
            nameShareButtons();
        }
    }

    // ── All lines ──────────────────────────────────────────────────────────────

    private void addLooks() {
        PriceLookPreset current = PriceLookPreset.of(session.style());
        sidebar.beginCard(text("section.look"), current != null ? LookPicker.nameOf(current) : text("custom"));
        LookPicker picker = sidebar.add("look", new LookPicker(
                screen.theme(), sidebar.x, sidebar.y, sidebar.w, current, look -> change(look::applyTo)));
        PriceEditorScreen.setTip(picker, "look");
        sidebar.nextRow(LookPicker.HEIGHT);
        addShareButtons();
        sidebar.endCard();
    }

    private void addShareButtons() {
        int w = (sidebar.w - 2) / 2;
        exportButton = sidebar.button(
                Variant.NEUTRAL, Component.empty(), sidebar.x, w, "export", this::exportStyle);
        importButton = sidebar.button(
                Variant.NEUTRAL, Component.empty(), sidebar.x + sidebar.w - w, w, "import", this::importStyle);
        nameShareButtons();
        sidebar.nextRow();
        if (importProblem != null) {
            sidebar.paragraph(text("import_problem." + key(importProblem)));
            importProblem = null;
        }
    }

    private void nameShareButtons() {
        exportButton.setMessage(text("export"));
        importButton.setMessage(text("import"));
    }

    private void exportStyle() {
        screen.setClipboard(PriceStyleCode.of(session.style()));
        nameShareButtons();
        exportButton.setMessage(text("exported"));
        doneTicks = DONE_TICKS;
    }

    /** Shows the imported style right away. Undo takes it back, and nothing is saved yet. */
    private void importStyle() {
        PriceStyleCode.Result result = PriceStyleCode.read(screen.clipboard(), session.style());
        importProblem = result.problem();
        if (importProblem != null) {
            screen.edit(() -> {});
            return;
        }
        change(_ -> result.style());
        importButton.setMessage(text("imported"));
        doneTicks = DONE_TICKS;
    }

    private void addLines() {
        sidebar.beginCard(text("section.lines"), text("drag_to_reorder"));
        PriceStyle style = session.style();
        int disabled = session.disabledCount();
        if (disabled == 0) {
            session.setDisabledHidden(false); // Or the next one would be gone right away.
        }
        List<UiRowContent> rows = session.listedLines().stream().map(line -> row(line, style.line(line))).toList();
        sidebar.reorderRows(LINES, text("section.lines"), rows, new UiReorderRows.Listener() {
            @Override
            public void onDrag(int from, int to) {
                session.previewMove(from, to);
            }

            @Override
            public void onMove(int from, int to) {
                screen.edit(() -> session.moveLine(from, to));
            }

            @Override
            public void onPress(int index) {
                screen.openLine(session.listedLines().get(index));
            }
        });
        sidebar.endRows();
        if (disabled > 0) {
            boolean hidden = session.isDisabledHidden();
            sidebar.button(
                    Variant.NEUTRAL, hidden ? text("show_disabled", disabled) : text("hide_disabled"), sidebar.x,
                    sidebar.w, "toggle_disabled", () -> screen.edit(() -> session.setDisabledHidden(!hidden)));
            sidebar.nextRow();
        }
        sidebar.endCard();
    }

    private UiRowContent row(PriceLine line, LineStyle own) {
        MutableComponent name = own.name().isEmpty() ? line.title().copy() : Component.literal(own.name());
        if (own.show() == Show.NEVER) {
            name.withColor(screen.theme().colors().textFaint() & 0xFFFFFF);
        }
        UiRowContent row = new UiRowContent(name);
        return own.show() == Show.ALWAYS ? row : row.withInfo(text("show_info." + key(own.show())));
    }

    private void addText() {
        Look look = session.style().look();
        sidebar.beginCard(text("section.text"), Component.empty());
        sidebar.label(text("labels"));
        sidebar.segments("labels", text("labels"), sidebar.controlX(), sidebar.controlW(),
                List.of(segment("labels.one"), segment("labels.by_source")),
                look.labelsByKind() ? 1 : 0,
                index -> session.edit(changeLook(l -> l.withLabelsByKind(index == 1))));
        sidebar.nextRow();
        Function<TextLook, UnaryOperator<PriceStyle>> labelSetter =
                changed -> changeLook(l -> l.withLabel(changed));
        if (look.labelsByKind()) {
            LabelColors colors = look.sourceColors();
            addSourceColor("bazaar", colors.bazaar(), LabelColors::withBazaar);
            addSourceColor("auction", colors.auction(), LabelColors::withAuction);
            addSourceColor("npc", colors.npc(), LabelColors::withNpc);
            sidebar.label(text("all_labels"));
            addToggles(look.label(), labelSetter);
            sidebar.nextRow();
        } else {
            addTextLook("color", look.label(), labelSetter);
        }
        addTextLook("prices", look.price(), changed -> changeLook(l -> l.withPrice(changed)));
        addTextLook("totals", look.total(), changed -> changeLook(l -> l.withTotal(changed)));
        sidebar.endCard();
    }

    /** Only the color, as the formatting is the same for all labels. */
    private void addSourceColor(String source, int color, BiFunction<LabelColors, Integer, LabelColors> setter) {
        sidebar.label(text("source." + source));
        sidebar.color(color, sidebar.controlX(), sidebar.controlW(), "source." + source,
                picked -> session.live(
                        changeLook(l -> l.withSourceColors(setter.apply(l.sourceColors(), picked)))));
        sidebar.nextRow();
    }

    private static UnaryOperator<PriceStyle> changeLook(UnaryOperator<Look> change) {
        return style -> style.withLook(change.apply(style.look()));
    }

    private void addLayout() {
        Look look = session.style().look();
        sidebar.beginCard(text("section.layout"), Component.empty());
        sidebar.label(text("columns"));
        sidebar.segments("columns", text("columns"), sidebar.controlX(), sidebar.controlW(),
                List.of(segment("columns.off"), segment("columns.on")),
                look.columns() ? 1 : 0, index -> session.edit(changeLook(l -> l.withColumns(index == 1))));
        sidebar.nextRow();
        addShortText("symbol", look.symbol(), SYMBOLS, (l, symbol) -> l.withSymbol(symbol));
        addShortText("divider", look.afterLabel(), DIVIDERS, (l, divider) -> l.withAfterLabel(divider));
        addShortText("unit", look.unit(), UNITS, (l, unit) -> l.withUnit(unit));
        sidebar.label(text("space_above"));
        sidebar.segments("space_above", text("space_above"), sidebar.controlX(), sidebar.controlW(),
                List.of(segment("space_above.on"), segment("space_above.off")),
                look.spaceAbove() ? 0 : 1,
                index -> session.edit(changeLook(l -> l.withSpaceAbove(index == 0))));
        sidebar.nextRow();
        sidebar.endCard();
    }

    /** A field for a text of a few letters, with a list of common ones. */
    private void addShortText(
            String key, String value, List<String> choices, BiFunction<Look, String, Look> setter) {
        Function<String, UnaryOperator<PriceStyle>> change =
                text -> changeLook(l -> setter.apply(l, text));
        sidebar.label(text(key));
        sidebar.field(text(key), sidebar.controlX(), sidebar.controlW() - PICK_W - UiTheme.GAP, text("none"), 12,
                value, key, typed -> session.type(key, change.apply(typed)));
        sidebar.dropdown(text("pick"), sidebar.controlX() + sidebar.controlW() - PICK_W, PICK_W, "pick_" + key, () -> {
            List<Item> items = new ArrayList<>();
            for (String choice : choices) {
                Component name = choice.isBlank() ? text("none") : Component.literal(choice.strip());
                items.add(Item.option(name, choice.equals(value), () -> change(change.apply(choice))));
            }
            return items;
        });
        sidebar.nextRow();
    }

    private void addNumbers() {
        PriceStyle style = session.style();
        NumberLook numbers = style.numbers();
        NumberFormatChoice format = NumberFormatChoice.of(style.amounts(), Show.ALWAYS.keys);
        sidebar.beginCard(text("section.numbers"), Component.empty());
        sidebar.setLabelWidth(NUMBERS_LABEL_W);
        addNumberFormat(style.amounts(), Show.ALWAYS.keys, changed -> s -> s.withAmounts(changed));
        sidebar.label(text("separators"));
        addChoices("separators", Separators.values(), numbers.separators(), PriceEditorPanels::separatorsExample,
                separators -> editNumbers(n -> n.withSeparators(separators)));
        sidebar.nextRow();
        if (format != NumberFormatChoice.EXACT) {
            sidebar.label(text("letters"));
            List<Segment> segments = new ArrayList<>();
            for (Letters letters : Letters.values()) {
                segments.add(segment("letters." + key(letters)));
            }
            sidebar.segments("letters", text("letters"), sidebar.controlX(), sidebar.controlW(), segments,
                    numbers.letters().ordinal(),
                    index -> editNumbers(n -> n.withLetters(Letters.values()[index])));
            sidebar.nextRow();
            sidebar.label(text("digits"));
            sidebar.stepper(text("digits"), sidebar.controlX(), numbers.digits(),
                    NumberLook.MIN_DIGITS, NumberLook.MAX_DIGITS, 1, "digits",
                    digits -> screen.edit(() -> editNumbers(n -> n.withDigits(digits))));
            sidebar.nextRow();
        }
        sidebar.endCard();
    }

    private static Component separatorsExample(Separators separators) {
        return Component.literal(NumberLook.DEFAULT.withSeparators(separators).format(1_234.5, true));
    }

    private void editNumbers(UnaryOperator<NumberLook> change) {
        session.edit(style -> style.withNumbers(change.apply(style.numbers())));
    }

    private void addAmounts() {
        PriceStyle style = session.style();
        sidebar.beginCard(text("section.amounts"), text("example_items", EXAMPLE.amount()));
        addCountDropdowns(style.amounts(), Show.ALWAYS.keys, changed -> s -> s.withAmounts(changed));
        sidebar.label(text("key_hint"));
        sidebar.toggle(style.keyHint(), "key_hint", on -> {
            session.edit(s -> s.withKeyHint(on));
            screen.preview().showAmountsKey(Key.NORMAL, false); // It never shows with a key held.
        });
        sidebar.nextRow();
        sidebar.endCard();
    }

    private void addNumberFormat(
            KeyAmounts amounts, Set<Key> usable,
            Function<KeyAmounts, UnaryOperator<PriceStyle>> setter) {
        NumberFormatChoice current = NumberFormatChoice.of(amounts, usable);
        sidebar.label(text("number_format"));
        sidebar.dropdown(formatLabel(current), "number_format", () -> {
            List<Item> items = new ArrayList<>();
            for (NumberFormatChoice choice : NumberFormatChoice.values()) {
                if (choice.usableFor(usable)) {
                    items.add(Item.option(formatLabel(choice), choice == current, () -> screen.edit(() -> {
                        session.edit(setter.apply(choice.applyTo(amounts)));
                        previewFormatChoice(choice, usable);
                    })));
                }
            }
            return items;
        });
        sidebar.nextRow();
    }

    private Component formatLabel(NumberFormatChoice choice) {
        if (choice == null) {
            return text("custom");
        }
        NumberLook numbers = session.style().numbers();
        return switch (choice) {
            case SHORT -> text("number_format.short", numbers.format(86_931, false));
            case EXACT -> text("number_format.exact", numbers.format(86_931, true));
            case EXACT_ON_SHIFT -> text("number_format.exact_on_shift");
            case EXACT_ON_CTRL -> text("number_format.exact_on_ctrl");
            case EXACT_ON_BOTH -> text("number_format.exact_on_both");
        };
    }

    private void previewFormatChoice(NumberFormatChoice choice, Set<Key> usable) {
        switch (choice) {
            case SHORT -> screen.preview().showAmountsKey(usable.contains(Key.NORMAL) ? Key.NORMAL : Key.SHIFT, false);
            case EXACT -> {}
            case EXACT_ON_SHIFT, EXACT_ON_BOTH -> screen.preview().showAmountsKey(Key.SHIFT, false);
            case EXACT_ON_CTRL -> screen.preview().showAmountsKey(Key.CTRL, !usable.contains(Key.NORMAL));
        }
    }

    /** Dropdowns for how many items have a price, normally and with each key. They show the price it gives. */
    private void addCountDropdowns(
            KeyAmounts amounts, Set<Key> usable,
            Function<KeyAmounts, UnaryOperator<PriceStyle>> setter) {
        for (Key key : Key.values()) {
            if (!usable.contains(key)) {
                continue;
            }
            Amounts current = amounts.at(key);
            boolean canFollow = key != Key.NORMAL && usable.contains(Key.NORMAL);
            boolean follows = canFollow && current.hasCountsOf(amounts.normal());
            Component label = canFollow && current.equals(amounts.normal()) ? text("counts.same") : priceExample(current);
            Consumer<Amounts> pick = counts -> screen.edit(() -> {
                session.edit(setter.apply(withCounts(amounts, key, counts, usable)));
                screen.preview().showAmountsKey(key, !usable.contains(Key.NORMAL));
            });
            String tipKey = "key." + key(key);
            sidebar.label(text(tipKey));
            sidebar.dropdown(label, tipKey, () -> {
                List<Item> items = new ArrayList<>();
                if (canFollow) {
                    items.add(Item.option(text("counts.same"), follows, () -> pick.accept(amounts.normal())));
                }
                for (CountChoice choice : CountChoice.values()) {
                    boolean selected = !follows && current.hasCountsOf(choice.counts);
                    Item item = Item.option(text("counts." + key(choice)), selected, () -> pick.accept(choice.counts))
                            .withHint(priceExample(current.withCountsOf(choice.counts)));
                    items.add(canFollow && items.size() == 1 ? item.withDivider() : item);
                }
                return items;
            });
            sidebar.nextRow();
        }
    }

    private Component priceExample(Amounts amounts) {
        return Component.literal(PriceLines.example(
                session.style().numbers(), amounts, EXAMPLE.bazaar().buy(), EXAMPLE.amount()));
    }

    /** Keys that change nothing keep doing so when the normal ones change. */
    private static KeyAmounts withCounts(KeyAmounts amounts, Key key, Amounts counts, Set<Key> usable) {
        KeyAmounts changed = amounts;
        for (Key other : Key.values()) {
            boolean follows = key == Key.NORMAL
                    && usable.contains(other)
                    && amounts.at(other).hasCountsOf(amounts.normal());
            if (other == key || follows) {
                changed = changed.with(other, amounts.at(other).withCountsOf(counts));
            }
        }
        return changed;
    }

    private enum CountChoice {
        ONE(true, false, false),
        HELD(false, true, false),
        STACK(false, false, true),
        ONE_AND_HELD(true, true, false),
        ONE_AND_STACK(true, false, true),
        ALL(true, true, true);

        final Amounts counts;

        CountChoice(boolean one, boolean held, boolean stack) {
            counts = new Amounts(one, held, stack, false);
        }
    }

    private enum NumberFormatChoice {
        // The first one that fits is the current one.
        SHORT(),
        EXACT(Key.NORMAL, Key.SHIFT, Key.CTRL),
        EXACT_ON_SHIFT(Key.SHIFT),
        EXACT_ON_CTRL(Key.CTRL),
        EXACT_ON_BOTH(Key.SHIFT, Key.CTRL);

        /** With these keys, numbers are written out. */
        final Set<Key> exact;

        NumberFormatChoice(Key... exact) {
            this.exact = Set.of(exact);
        }

        /** Null if it is none of them. */
        static NumberFormatChoice of(KeyAmounts amounts, Set<Key> usable) {
            for (NumberFormatChoice choice : values()) {
                if (usable.stream().allMatch(key -> amounts.at(key).fullNumbers() == choice.exact.contains(key))) {
                    return choice;
                }
            }
            return null;
        }

        KeyAmounts applyTo(KeyAmounts amounts) {
            KeyAmounts changed = amounts;
            for (Key key : Key.values()) {
                changed = changed.with(key, amounts.at(key).withFullNumbers(exact.contains(key)));
            }
            return changed;
        }

        boolean usableFor(Set<Key> usable) {
            return switch (this) {
                case SHORT, EXACT -> true;
                case EXACT_ON_SHIFT -> usable.contains(Key.NORMAL) && usable.contains(Key.SHIFT);
                case EXACT_ON_CTRL -> usable.contains(Key.CTRL) && (usable.contains(Key.NORMAL) || usable.contains(Key.SHIFT));
                case EXACT_ON_BOTH -> usable.contains(Key.NORMAL) && usable.contains(Key.SHIFT) && usable.contains(Key.CTRL);
            };
        }
    }

    /** A card for a text that can be switched off. {@code more} adds the rows that only it has. */
    private void addExtra(
            String key,
            Function<PriceStyle, Extra> getter,
            BiFunction<PriceStyle, Extra, PriceStyle> setter,
            Runnable more) {
        Extra extra = getter.apply(session.style());
        // Changes start from the current one, which can have other changes since the sidebar was built.
        Function<UnaryOperator<Extra>, UnaryOperator<PriceStyle>> changing =
                change -> style -> setter.apply(style, change.apply(getter.apply(style)));
        sidebar.beginCard(text("section." + key), Component.empty());
        sidebar.label(text("text"));
        UiButton toggle = sidebar.toggle(
                extra.on(), "show_" + key, on -> session.edit(changing.apply(e -> e.withOn(on))));
        int fieldX = toggle.getRight() + UiTheme.GAP;
        sidebar.field(text("text"), fieldX, sidebar.x + sidebar.w - fieldX, defaultText(key),
                        PriceStyle.MAX_TEXT, extra.text(), "extra_text",
                        typed -> session.type(key, changing.apply(e -> e.withText(typed))))
                .active = extra.on();
        sidebar.nextRow();
        if (extra.on()) {
            addTextLook("color", extra.look(), changed -> changing.apply(e -> e.withLook(changed)));
            more.run();
        }
        sidebar.endCard();
    }

    private void addWarnPercent() {
        addStepperRow("warn_from", session.style().warnPercent(), PriceStyle.MIN_WARN_PERCENT,
                PriceStyle.MAX_WARN_PERCENT, 10, "percent_of_average", PriceStyle::withWarnPercent);
    }

    /** What the tooltip says while the field is empty. */
    private static Component defaultText(String key) {
        return Component.translatable("skyblock_enhancements.price_tooltip." + key);
    }

    // ── One line ───────────────────────────────────────────────────────────────

    private void buildLine(PriceLine line) {
        PriceStyle style = session.style();
        LineStyle own = style.line(line);

        sidebar.beginCard();
        sidebar.iconButton(Variant.NEUTRAL, "back", text("back"), sidebar.x, "back", screen::closeLine);
        int fieldX = sidebar.x + UiSidebar.CONTROL_H + UiTheme.GAP;
        sidebar.field(text("name"), fieldX, sidebar.x + sidebar.w - fieldX, line.title(), PriceStyle.MAX_TEXT,
                own.name(), "name", typed -> session.type("name", s -> s.withLine(line, l -> l.withName(typed))));
        sidebar.nextRow();
        sidebar.label(text("show"));
        addChoices("show", Show.values(), own.show(), show -> text("show." + key(show)), show -> {
            session.edit(s -> s.withLine(line, l -> l.withShow(show)));
            screen.preview().switchToShow(line);
        });
        sidebar.nextRow();
        if (line == PriceLine.MOTES_SELL) {
            addStepperRow("burgers", style.burgers(), 0, PriceStyle.MAX_BURGERS, 1, "burger_bonus",
                    PriceStyle::withBurgers);
        }
        sidebar.endCard();

        if (line != PriceLine.AGE && line != PriceLine.TREND && own.show() != Show.NEVER) {
            addLineAmounts(line, style, own);
        }

        sidebar.beginCard(text("section.text"), own.hasOwnLook() ? text("custom") : Component.empty());
        sidebar.setLabelWidth(LINE_TEXT_LABEL_W);
        addTextLook("label", style.labelOf(line), changed -> s -> s.withLine(line, l -> l.withLabel(changed)));
        addTextLook("price", style.priceOf(line), changed -> s -> s.withLine(line, l -> l.withPrice(changed)));
        if (line.hasTotalLook()) {
            String label = line == PriceLine.SPREAD ? "percent" : line == PriceLine.ALL_STARS ? "stars_left" : "total";
            addTextLook(label, style.totalOf(line), changed -> s -> s.withLine(line, l -> l.withTotal(changed)));
        }
        if (own.hasOwnLook()) {
            addResetAndApply(
                    "reset_text", s -> s.withLine(line, LineStyle::withoutOwnLook),
                    "apply_to_all", s -> s.withLookOfLine(line));
        }
        sidebar.endCard();
    }

    /** Starts with what all lines have. Changing it here gives this line its own. */
    private void addLineAmounts(PriceLine line, PriceStyle style, LineStyle own) {
        boolean custom = own.amounts() != null;
        KeyAmounts amounts = style.amountsOf(line);
        Component example = line.isPrice ? text("example_items", EXAMPLE.amount()) : Component.empty();
        sidebar.beginCard(text(line.isPrice ? "section.amounts" : "section.numbers"), custom ? text("custom") : example);
        Set<Key> usable = own.show().keys;
        Function<KeyAmounts, UnaryOperator<PriceStyle>> setter =
                changed -> s -> s.withLine(line, l -> l.withAmounts(changed));
        if (line.isPrice) {
            addCountDropdowns(amounts, usable, setter);
        }
        addNumberFormat(amounts, usable, setter);
        if (custom) {
            addResetAndApply(
                    "reset_amounts", s -> s.withLine(line, l -> l.withAmounts(null)),
                    line.isPrice ? "apply_amounts" : "apply_format", s -> s.withAmountsOfLine(line));
        }
        sidebar.endCard();
    }

    /** For the settings a line has of its own. */
    private void addResetAndApply(
            String resetTip, UnaryOperator<PriceStyle> reset, String applyTip, UnaryOperator<PriceStyle> apply) {
        int width = (sidebar.w - UiTheme.GAP) / 2;
        sidebar.button(Variant.NEUTRAL, text("reset"), sidebar.x, width, resetTip, () -> change(reset));
        sidebar.button(Variant.NEUTRAL, text("apply_to_all"), sidebar.x + sidebar.w - width, width, applyTip,
                () -> change(apply));
        sidebar.nextRow();
    }

    // ── Shared ─────────────────────────────────────────────────────────────────

    /** A row with a number, and a text after it that says what it is. */
    private void addStepperRow(
            String key, int value, int min, int max, int step, String unit,
            BiFunction<PriceStyle, Integer, PriceStyle> setter) {
        sidebar.label(text(key));
        UiStepper stepper = sidebar.stepper(text(key), sidebar.controlX(), value, min, max, step, key,
                changed -> session.edit(style -> setter.apply(style, changed)));
        sidebar.labelAt(text(unit), stepper.getX() + stepper.getWidth() + 2 * UiTheme.GAP);
        sidebar.nextRow();
    }

    /** A row with the color and formatting of a text. {@code setter} makes the change that uses another one. */
    private void addTextLook(String label, TextLook look, Function<TextLook, UnaryOperator<PriceStyle>> setter) {
        sidebar.label(text(label));
        int colorW = sidebar.controlW() - TOGGLES_W - UiTheme.GAP;
        sidebar.color(look.color(), sidebar.controlX(), colorW, "color",
                color -> session.live(setter.apply(look.withColor(color))));
        addToggles(look, setter);
        sidebar.nextRow();
    }

    /** The formatting of a text, at the right end of the row. */
    private void addToggles(TextLook look, Function<TextLook, UnaryOperator<PriceStyle>> setter) {
        int x = sidebar.x + sidebar.w - TOGGLES_W;
        x = addToggle(x, "bold", ChatFormatting.BOLD, look.bold(), setter.apply(look.withBold(!look.bold())));
        x = addToggle(x, "italic", ChatFormatting.ITALIC, look.italic(), setter.apply(look.withItalic(!look.italic())));
        x = addToggle(x, "underlined", ChatFormatting.UNDERLINE, look.underlined(),
                setter.apply(look.withUnderlined(!look.underlined())));
        addToggle(x, "strikethrough", ChatFormatting.STRIKETHROUGH, look.strikethrough(),
                setter.apply(look.withStrikethrough(!look.strikethrough())));
    }

    private int addToggle(int x, String key, ChatFormatting format, boolean on, UnaryOperator<PriceStyle> change) {
        sidebar.button(Variant.NEUTRAL, text("letter." + key).copy().withStyle(format), x, TOGGLE_W, key,
                () -> change(change)).setSelected(on);
        return x + TOGGLE_W + TOGGLE_GAP;
    }

    /** A dropdown with every value of an enum. */
    private <E> void addChoices(String tip, E[] values, E current, Function<E, Component> name, Consumer<E> pick) {
        sidebar.dropdown(name.apply(current), tip, () -> Arrays.stream(values)
                .map(value -> Item.option(
                        name.apply(value), value == current, () -> screen.edit(() -> pick.accept(value))))
                .toList());
    }

    private void change(UnaryOperator<PriceStyle> change) {
        screen.edit(() -> session.edit(change));
    }

    private static Segment segment(String key) {
        return new Segment(text(key), text("tip." + key), false);
    }

    private static String key(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private static Component text(String key, Object... args) {
        return PriceEditorScreen.text(key, args);
    }
}
