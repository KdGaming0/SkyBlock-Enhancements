package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LayoutSlots;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LayoutUse;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LockCornerPosition;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LockedDropMode;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotBindLineStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotBindVisibility;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLayoutCode;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLineShape;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLook;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotManager;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotSetup;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode;
import com.github.kd_gaming1.skyblockenhancements.util.IslandChecklist;
import com.github.kd_gaming1.skyblockenhancements.util.SkyblockIslands;
import com.github.kdgaming0.enhancedui.UiGraphic;
import com.github.kdgaming0.enhancedui.UiTexts;
import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.layout.UiScrollArea;
import com.github.kdgaming0.enhancedui.layout.UiSidebar;
import com.github.kdgaming0.enhancedui.popup.UiPopupMenu.Item;
import com.github.kdgaming0.enhancedui.widget.UiButton.Variant;
import com.github.kdgaming0.enhancedui.widget.UiButton;
import com.github.kdgaming0.enhancedui.widget.UiRowContent;
import com.github.kdgaming0.enhancedui.widget.UiSegmentedControl.Segment;
import com.github.kdgaming0.enhancedui.widget.UiSlider;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** What the sidebar of {@link SlotEditorScreen} shows: first the edited layout, then the settings for all of them. */
final class SlotEditorPanels {

    static final String NEW_NAME = "new_name";

    private static final int BUTTON_GAP = 2;
    private static final int COPIED_TICKS = 30;
    /** For the cards with settings, which have longer labels than usual. */
    private static final int SETTINGS_LABEL_W = 62;

    private final SlotEditorScreen screen;
    private final SlotEditorSession session;
    private final List<BindRow> bindRows = new ArrayList<>();
    private UiSidebar sidebar;
    private UiButton exportButton;
    /** How long the button for exporting still says that it worked. */
    private int copiedTicks;
    /** Why the last code could not be imported, until the sidebar is built again. Null if it could. */
    private ShareCode.Problem importProblem;

    SlotEditorPanels(SlotEditorScreen screen, SlotEditorSession session) {
        this.screen = screen;
        this.session = session;
    }

    void build(UiScrollArea area) {
        sidebar = new UiSidebar(screen, area);
        bindRows.clear();
        copiedTicks = 0;
        if (session.isMakingLayout()) {
            addNewLayout();
        } else {
            if (SlotManager.areLayoutsReadOnly()) {
                sidebar.beginCard(text("section.not_saved"), Component.empty());
                sidebar.paragraph(text("not_saved"));
                sidebar.endCard();
            }
            addLayout();
            addBinds();
            addLocks();
            addLockSettings();
            addBindSettings();
            addOther();
        }
        sidebar.finish();
    }

    /** The inventory slot of the bind the mouse is over in the list, or -1. */
    int markedBind() {
        return bindRows.stream().filter(BindRow::isMarked).findFirst().map(row -> row.source).orElse(-1);
    }

    // ── New layout ─────────────────────────────────────────────────────────────

    private void addNewLayout() {
        sidebar.beginCard(text("new"), Component.empty());
        sidebar.field(text("name"), sidebar.x, sidebar.w, Component.literal(session.draftDefaultName()),
                SlotLayout.MAX_NAME, session.draftName(), NEW_NAME, session::nameDraft);
        sidebar.nextRow();
        addUse(false);
        addLockChoice(session.draftHasOwnLocks(), session::setDraftOwnLocks);
        int w = (sidebar.w - BUTTON_GAP) / 2;
        sidebar.button(Variant.NEUTRAL, CommonComponents.GUI_CANCEL, sidebar.x, w, "new_cancel", screen::closeNewLayout);
        sidebar.button(Variant.PRIMARY, text("create"), sidebar.x + sidebar.w - w, w, "new_create", screen::createLayout);
        sidebar.nextRow();
        sidebar.endCard();
    }

    private void addLockChoice(boolean own, Consumer<Boolean> onChange) {
        addEither("locks", text("section.locks"), "profile", "own", own, onChange);
    }

    /** A row with two choices, which are texts below {@code key}. {@code onChange} gets whether it is the second one. */
    private void addEither(
            String key, Component label, String first, String second, boolean isSecond, Consumer<Boolean> onChange) {
        sidebar.label(label);
        sidebar.segments(key, label, sidebar.controlX(), sidebar.controlW(),
                List.of(segment(key + "." + first), segment(key + "." + second)), isSecond ? 1 : 0,
                index -> onChange.accept(index == 1));
        sidebar.nextRow();
    }

    // ── The edited layout ──────────────────────────────────────────────────────

    /** Shown for every layout in the list, so that nothing else has to explain it. */
    private Component describeUse(SlotLayout layout) {
        List<String> islands = layout.islands();
        return switch (session.useOf(layout)) {
            case EVERYWHERE -> session.setup().layouts().stream().allMatch(other -> other.islands().isEmpty())
                    ? text("use.everywhere")
                    : text("used.everywhere_else");
            case ISLANDS -> switch (islands.size()) {
                case 0 -> text("used.no_islands");
                case 1 -> SkyblockIslands.name(islands.getFirst());
                default -> text("used.islands", SkyblockIslands.name(islands.getFirst()), islands.size() - 1);
            };
            case OFF -> text("use.off");
        };
    }

    private void addLayout() {
        SlotSetup setup = session.setup();
        SlotLayout selected = setup.selected();
        sidebar.beginCard(text("section.layout"), selected.isDefault() ? text("per_profile") : Component.empty());
        sidebar.dropdown(Component.literal(selected.name()), sidebar.x, sidebar.w,
                selected.isDefault() ? "layout.default" : "layout",
                () -> setup.layouts().stream()
                        .map(layout -> Item.option(
                                        Component.literal(layout.name()),
                                        layout == selected,
                                        () -> screen.edit(() -> session.edit(s -> s.withSelectedId(layout.id()))))
                                .withHint(describeUse(layout)))
                        .toList());
        sidebar.nextRow();
        int half = (sidebar.w - BUTTON_GAP) / 2;
        sidebar.button(Variant.NEUTRAL, text("new"), sidebar.x, half, "new", screen::openNewLayout);
        sidebar.button(Variant.NEUTRAL, UiTexts.IMPORT, sidebar.x + sidebar.w - half, half, "import", this::importLayout);
        sidebar.nextRow();
        if (importProblem != null) {
            sidebar.paragraph(text("import_problem." + importProblem.name().toLowerCase(Locale.ROOT)));
            importProblem = null;
        }
        sidebar.divider();
        if (!selected.isDefault()) {
            sidebar.label(text("name"));
            sidebar.field(text("name"), sidebar.controlX(), sidebar.controlW(), text("name"), SlotLayout.MAX_NAME,
                    selected.name(), "name", session::rename);
            sidebar.nextRow();
        }
        addUse(selected.isDefault());
        int w = (sidebar.w - 2 * BUTTON_GAP) / 3;
        sidebar.button(Variant.NEUTRAL, text("duplicate"), sidebar.x, w, "duplicate",
                () -> screen.edit(() -> session.duplicate(text("copy_name", selected.name()).getString())));
        exportButton = sidebar.button(
                Variant.NEUTRAL, UiTexts.EXPORT, sidebar.x + (sidebar.w - w) / 2, w, "export", this::exportLayout);
        UiButton delete = sidebar.button(Variant.DANGER, UiTexts.DELETE, sidebar.x + sidebar.w - w, w,
                selected.isDefault() ? "delete.default" : "delete", screen::deleteLayout);
        delete.active = !selected.isDefault();
        sidebar.nextRow();
        sidebar.endCard();
    }

    /** The default layout cannot be for islands. It is what is left for everywhere, so it is not turned off here. */
    private void addUse(boolean isDefault) {
        LayoutUse shown = session.shownUse();
        List<LayoutUse> uses = isDefault
                ? List.of(LayoutUse.EVERYWHERE, LayoutUse.OFF)
                : List.of(LayoutUse.EVERYWHERE, LayoutUse.ISLANDS, LayoutUse.OFF);
        boolean cannotTurnOff = isDefault && shown == LayoutUse.EVERYWHERE;
        sidebar.label(text("use"));
        sidebar.segments("use", text("use"), sidebar.controlX(), sidebar.controlW(),
                uses.stream()
                        .map(use -> use == LayoutUse.OFF && cannotTurnOff
                                ? new Segment(text("use.off"), text("tip.use.off.default"), true)
                                : segment("use." + use.name().toLowerCase(Locale.ROOT)))
                        .toList(),
                uses.indexOf(shown), index -> session.setUse(uses.get(index)));
        sidebar.nextRow();
        if (shown == LayoutUse.ISLANDS) {
            addIslands();
        }
    }

    private void addIslands() {
        sidebar.label(text("islands"));
        List<String> used = session.setup().layouts().stream().flatMap(layout -> layout.islands().stream()).toList();
        IslandChecklist.add(sidebar, screen, "islands", () -> text("choose_islands"),
                session::shownIslands, session::toggleIsland, IslandChecklist.all(used),
                choice -> {
                    SlotLayout owner = session.setup().layoutFor(choice.island());
                    return owner == null || choice.chosen()
                            ? choice.item()
                            : choice.item().withHint(IslandChecklist.usedBy(screen, owner.name())).enabledIf(false);
                });
    }

    private void exportLayout() {
        screen.setClipboard(SlotLayoutCode.of(session.setup().selected()));
        exportButton.setMessage(UiTexts.COPIED);
        copiedTicks = COPIED_TICKS;
    }

    /** Shows the imported layout right away. Undo takes it back, and nothing is saved yet. */
    private void importLayout() {
        SlotLayoutCode.Result result = SlotLayoutCode.read(screen.clipboard());
        importProblem = result.problem();
        screen.edit(() -> {
            if (result.layout() != null) {
                session.importLayout(result.layout());
            }
        });
    }

    void tick() {
        if (copiedTicks > 0 && --copiedTicks == 0) {
            exportButton.setMessage(UiTexts.EXPORT);
        }
    }

    private void addBinds() {
        LayoutSlots slots = session.setup().selected().slots();
        boolean empty = slots.binds().isEmpty();
        sidebar.beginCard(text("section.binds"), empty ? Component.empty() : text("binds_hint"));
        slots.binds().entrySet().stream()
                .sorted(Map.Entry.<Integer, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .forEach(bind -> addBind(bind.getKey(), bind.getValue()));
        if (empty) {
            sidebar.paragraph(text("no_binds"));
        } else {
            sidebar.endRows();
            sidebar.button(Variant.NEUTRAL, text("remove_binds"), sidebar.x, sidebar.w, "remove_binds",
                    () -> screen.edit(() -> session.edit(setup -> setup.withSlots(LayoutSlots::withoutBinds))));
            sidebar.nextRow();
        }
        sidebar.endCard();
    }

    private void addBind(int source, int hotbar) {
        ItemStack item = SlotPreview.itemIn(source);
        UiRowContent content = new UiRowContent(item.isEmpty() ? text("empty_slot") : item.getHoverName())
                .withSlot(UiGraphic.of(item))
                .withInfo(text("hotbar_slot", hotbar + 1));
        BindRow row = sidebar.add("bind." + source, new BindRow(
                screen.theme(), sidebar.x, sidebar.y, sidebar.w, source, content, () -> screen.onUnbind(source)));
        bindRows.add(row);
        sidebar.y += row.getHeight();
    }

    private void addLocks() {
        SlotSetup setup = session.setup();
        sidebar.beginCard(text("section.locks"), count("slots", Long.bitCount(setup.locks())));
        if (!setup.selected().isDefault()) {
            addLockChoice(setup.selected().slots().ownLocks() != null, own -> session.edit(s -> s.withOwnLocks(own)));
        }
        UiButton unlock = sidebar.button(Variant.NEUTRAL, text("unlock_all"), sidebar.x, sidebar.w, "unlock_all",
                () -> screen.edit(() -> session.edit(s -> s.withLocks(0))));
        unlock.active = setup.locks() != 0;
        sidebar.nextRow();
        sidebar.endCard();
    }

    // ── For all layouts ────────────────────────────────────────────────────────

    private void beginSettings(String section) {
        sidebar.beginCard(text("section." + section), text("for_all"));
        sidebar.setLabelWidth(SETTINGS_LABEL_W);
    }

    private void addLockSettings() {
        SlotLook look = session.setup().look();
        beginSettings("lock_settings");
        addChoice("drop", LockedDropMode.values(), look.dropMode(), SlotLook::withDropMode);
        addChoice("padlock", LockCornerPosition.values(), look.corner(), SlotLook::withCorner);
        sidebar.label(text("tint"));
        UiButton tint = sidebar.toggle(look.tint(), "tint", on -> session.editLook(l -> l.withTint(on)));
        int colorX = tint.getRight() + UiTheme.GAP;
        sidebar.color(look.tintColor(), true, colorX, sidebar.x + sidebar.w - colorX, "tint_color",
                color -> session.previewLook(l -> l.withTintColor(color)));
        sidebar.nextRow();
        sidebar.endCard();
    }

    private void addBindSettings() {
        SlotLook look = session.setup().look();
        beginSettings("bind_settings");
        addChoice("outlines", SlotBindVisibility.values(), look.outlines(), SlotLook::withOutlines);
        addChoice("lines", SlotBindVisibility.values(), look.lines(), SlotLook::withLines);
        addEither("lines_for", text("lines_for"), "all", "hovered", look.hoveredLines(),
                hovered -> session.editLook(l -> l.withHoveredLines(hovered)));
        screen.controls().find("lines_for").active = look.lines() != SlotBindVisibility.HIDDEN;
        sidebar.label(text("line_style"));
        sidebar.segments("line_style", text("line_style"), sidebar.controlX(), sidebar.controlW(),
                Arrays.stream(SlotBindLineStyle.values()).map(style -> new Segment(nameOf(style))).toList(),
                look.lineShape().style().ordinal(),
                index -> editShape(shape -> shape.withStyle(SlotBindLineStyle.values()[index])));
        sidebar.nextRow();
        sidebar.label(text("line_width"));
        // Sliders only have whole numbers, so this one counts tenths of a pixel.
        addPixels("line_width", sidebar.controlX(),
                Math.round(SlotLineShape.MIN_WIDTH * 10), Math.round(SlotLineShape.MAX_WIDTH * 10),
                shape -> Math.round(shape.width() * 10), (shape, tenths) -> shape.withWidth(tenths / 10f))
                .withValueText(tenths -> text("pixels", String.valueOf(tenths / 10f)));
        sidebar.nextRow();
        sidebar.label(text("dashed"));
        UiButton dashed = sidebar.toggle(
                look.lineShape().dashed(), "dashed", on -> editShape(shape -> shape.withDashed(on)));
        UiSlider dashLength = addPixels("dash_length", dashed.getRight() + UiTheme.GAP,
                SlotLineShape.MIN_DASH, SlotLineShape.MAX_DASH, SlotLineShape::dashLength, SlotLineShape::withDashLength);
        dashLength.active = look.lineShape().dashed();
        sidebar.nextRow();
        sidebar.label(text("gradient"));
        sidebar.toggle(look.gradient(), "gradient", on -> session.editLook(l -> l.withGradient(on)));
        sidebar.nextRow();
        addEither("colors", text("colors"), "own", "rarity", look.matchRarity(),
                rarity -> session.editLook(l -> l.withMatchRarity(rarity)));
        addColor("source_color", look.sourceColor(), SlotLook::withSourceColor);
        addColor("target_color", look.targetColor(), SlotLook::withTargetColor);
        addColor("line_color", look.lineColor(), SlotLook::withLineColor);
        screen.controls().find("line_color").active = !look.gradient();
        sidebar.endCard();
    }

    private void editShape(UnaryOperator<SlotLineShape> change) {
        session.editLook(look -> look.withLineShape(change));
    }

    /** A slider that goes on to the end of the row. */
    private UiSlider addPixels(
            String key,
            int x,
            int min,
            int max,
            ToIntFunction<SlotLineShape> getter,
            BiFunction<SlotLineShape, Integer, SlotLineShape> setter) {
        return sidebar.slider(text(key), x, sidebar.x + sidebar.w - x, min, max, key,
                        () -> getter.applyAsInt(session.setup().look().lineShape()),
                        value -> session.previewLook(
                                look -> look.withLineShape(shape -> setter.apply(shape, value))))
                .withValueText(value -> text("pixels", value));
    }

    private void addOther() {
        beginSettings("other");
        sidebar.label(text("sounds"));
        sidebar.toggle(session.setup().look().sounds(), "sounds", on -> session.editLook(l -> l.withSounds(on)));
        sidebar.nextRow();
        sidebar.endCard();
    }

    private <E extends Enum<E>> void addChoice(
            String key, E[] values, E current, BiFunction<SlotLook, E, SlotLook> setter) {
        sidebar.label(text(key));
        sidebar.dropdown(nameOf(current), key, () -> Arrays.stream(values)
                .map(value -> Item.option(nameOf(value), value == current,
                        () -> screen.edit(() -> session.editLook(look -> setter.apply(look, value)))))
                .toList());
        sidebar.nextRow();
    }

    private void addColor(String key, int color, BiFunction<SlotLook, Integer, SlotLook> setter) {
        sidebar.label(text(key));
        sidebar.color(color, true, sidebar.controlX(), sidebar.controlW(), key,
                picked -> session.previewLook(look -> setter.apply(look, picked)));
        sidebar.nextRow();
    }

    // ── Texts ──────────────────────────────────────────────────────────────────

    /** Some are also used by the config screen. Only those for "while holding" have a place for the key. */
    private static Component nameOf(Enum<?> value) {
        return Component.translatable(
                "skyblock_enhancements.midnightconfig.enum."
                        + value.getDeclaringClass().getSimpleName() + "." + value.name(),
                SlotManager.editKeyName());
    }

    private static Segment segment(String key) {
        return new Segment(text(key), text("tip." + key), false);
    }

    private static Component count(String key, int count) {
        return count == 1 ? text(key + ".one") : text(key, count);
    }

    private static Component text(String key, Object... args) {
        return SlotEditorScreen.text(key, args);
    }
}
