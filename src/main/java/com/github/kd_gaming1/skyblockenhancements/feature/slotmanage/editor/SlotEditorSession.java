package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LayoutSlots;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LayoutUse;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLayoutList;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLook;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotSetup;
import com.github.kd_gaming1.skyblockenhancements.util.FreeNames;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import com.github.kdgaming0.enhancedui.UiHistory;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.UnaryOperator;

/** The unsaved changes behind {@link SlotEditorScreen}, with Undo and the layout that is being made. */
final class SlotEditorSession {

    private static final int MAX_UNDO_DEPTH = 100;

    private final SlotSetup opened;
    private final UiHistory<SlotSetup> history;
    /** Gives a layout without a name one with this number. */
    private final IntFunction<String> defaultName;
    /** A layout that is only added with Create. Null unless one is being made. */
    private SlotLayout draft;
    private LayoutUse draftUse;
    /** The layout that is for islands but has none yet, which is nothing to save. Null if there is none. */
    private String withoutIslandsYet;

    SlotEditorSession(SlotSetup opened, IntFunction<String> defaultName) {
        this.opened = opened;
        this.history = new UiHistory<>(opened, MAX_UNDO_DEPTH);
        this.defaultName = defaultName;
    }

    UiHistory<SlotSetup> history() {
        return history;
    }

    SlotSetup setup() {
        return history.current();
    }

    /** Looking at another layout is no reason to ask before closing. */
    boolean hasUnsavedChanges() {
        return !setup().withSelectedId(opened.selectedId()).equals(opened);
    }

    /** With a name of its own for every layout. */
    SlotSetup finished() {
        SlotSetup setup = setup();
        for (SlotLayout layout : setup.layouts()) {
            if (layout.isDefault()) {
                continue; // Always keeps its name.
            }
            String name = layout.name().strip();
            String used = name.isEmpty()
                    ? unusedName(setup, setup.layouts().size())
                    : freeName(setup, name, layout.id());
            setup = setup.withSelectedId(layout.id()).withSelected(l -> l.withName(used));
        }
        return setup.withSelectedId(setup().selected().id());
    }

    private String unusedName(SlotSetup setup, int firstNumber) {
        return FreeNames.numbered(defaultName, firstNumber, name -> isNameTaken(setup, name, null));
    }

    /** For a layout that is about to be added. */
    private String newName(String name) {
        return freeName(setup(), FreeNames.cut(name.strip(), SlotLayout.MAX_NAME), null);
    }

    /**
     * With a number if another layout than the one with {@code ownId} has this name, since layouts can be switched to
     * by name, which ignores case.
     */
    private static String freeName(SlotSetup setup, String name, String ownId) {
        return FreeNames.free(name, SlotLayout.MAX_NAME, taken -> isNameTaken(setup, taken, ownId));
    }

    private static boolean isNameTaken(SlotSetup setup, String name, String ownId) {
        return setup.layouts().stream()
                .anyMatch(layout -> !layout.id().equals(ownId) && layout.name().strip().equalsIgnoreCase(name));
    }

    // ── Changes ────────────────────────────────────────────────────────────────

    void edit(UnaryOperator<SlotSetup> change) {
        history.push(change.apply(setup()));
    }

    void editLook(UnaryOperator<SlotLook> change) {
        edit(setup -> setup.withLook(change.apply(setup.look())));
    }

    /** For a color that is still being picked, which is one step. */
    void previewLook(UnaryOperator<SlotLook> change) {
        history.replaceCurrent(setup().withLook(change.apply(setup().look())));
    }

    /** Can be called for every typed character. It can be empty until {@link #finished}. Not for the default layout. */
    void rename(String name) {
        if (setup().selected().isDefault()) {
            return;
        }
        String id = setup().selected().id();
        String free = name.isBlank() ? "" : freeName(setup(), name.strip(), id);
        history.pushTyping("name:" + id, setup().withSelected(layout -> layout.withName(free)));
    }

    /** Returns whether the slot is locked now. */
    boolean toggleLock(int slot) {
        long bit = 1L << slot;
        edit(setup -> setup.withLocks(setup.locks() ^ bit));
        return (setup().locks() & bit) != 0;
    }

    /** In either order. Returns false if they cannot be bound, as only one of them can be in the hotbar. */
    boolean bind(int slot, int other) {
        if (!LayoutSlots.areOpposite(slot, other)) {
            return false;
        }
        int hotbar = LayoutSlots.isHotbar(slot) ? slot : other;
        int source = hotbar == slot ? other : slot;
        edit(setup -> setup.withSlots(slots -> slots.withBind(source, hotbar)));
        return true;
    }

    /** Returns false if the slot has no binds. */
    boolean unbind(int slot) {
        SlotSetup before = setup();
        edit(setup -> setup.withSlots(slots -> slots.withoutBindsOf(slot)));
        return !before.equals(setup());
    }

    void duplicate(String name) {
        SlotLayout copy = new SlotLayout(SlotLayoutList.newId(), newName(name), setup().selected().slots());
        edit(setup -> setup.withNew(copy));
    }

    /** Adds a layout from a code. Islands that another layout has stay there. */
    void importLayout(SlotLayout imported) {
        String readable = TextUtil.toReadable(imported.name()).replace('\n', ' ').strip();
        String name = readable.isEmpty() ? unusedName(setup(), setup().layouts().size() + 1) : newName(readable);
        SlotLayout added = imported.withName(name).withIslands(
                imported.islands().stream().filter(island -> setup().layoutFor(island) == null).toList());
        edit(setup -> setup.withNew(added));
    }

    // ── Where layouts are used ─────────────────────────────────────────────────

    LayoutUse useOf(SlotLayout layout) {
        LayoutUse use = setup().useOf(layout);
        return use == LayoutUse.OFF && layout.id().equals(withoutIslandsYet) ? LayoutUse.ISLANDS : use;
    }

    /** The layout that is being made, or the selected one. */
    private SlotLayout shown() {
        return isMakingLayout() ? draft : setup().selected();
    }

    LayoutUse shownUse() {
        return isMakingLayout() ? draftUse : useOf(shown());
    }

    void setUse(LayoutUse use) {
        if (isMakingLayout()) {
            draftUse = use;
            return;
        }
        edit(setup -> setup.withUse(use));
        withoutIslandsYet = use == LayoutUse.ISLANDS ? shown().id() : null;
    }

    List<String> shownIslands() {
        return shown().islands();
    }

    void toggleIsland(String island) {
        List<String> islands = new ArrayList<>(shownIslands());
        if (!islands.remove(island)) {
            islands.add(island);
        }
        if (isMakingLayout()) {
            draft = draft.withIslands(islands);
            return;
        }
        withoutIslandsYet = setup().selected().id(); // Stays for islands without the last one.
        edit(setup -> setup.withSelected(layout -> layout.withIslands(islands)));
    }

    /** After Undo and Redo, which are about the saved state. */
    void onHistoryMoved() {
        discardDraft();
        withoutIslandsYet = null;
    }

    // ── New layout ─────────────────────────────────────────────────────────────

    boolean isMakingLayout() {
        return draft != null;
    }

    void startDraft() {
        history.endTyping();
        draft = new SlotLayout(SlotLayoutList.newId(), "", LayoutSlots.EMPTY);
        draftUse = LayoutUse.EVERYWHERE;
    }

    void discardDraft() {
        draft = null;
    }

    String draftName() {
        return draft.name();
    }

    /** The name it gets if none is typed. */
    String draftDefaultName() {
        return unusedName(setup(), setup().layouts().size() + 1);
    }

    boolean draftHasOwnLocks() {
        return draft.slots().ownLocks() != null;
    }

    void nameDraft(String name) {
        draft = draft.withName(name);
    }

    void setDraftOwnLocks(boolean ownLocks) {
        draft = draft.withSlots(draft.slots().withOwnLocksUsed(ownLocks));
    }

    void createDraft() {
        LayoutUse use = draftUse;
        SlotLayout layout = draft
                .withName(draft.name().isBlank() ? draftDefaultName() : newName(draft.name()))
                .withIslands(use == LayoutUse.ISLANDS ? draft.islands() : List.of());
        edit(setup -> setup.withNew(layout).withUse(use));
        withoutIslandsYet = use == LayoutUse.ISLANDS ? layout.id() : null;
        draft = null;
    }

    // ── For the preview ────────────────────────────────────────────────────────

    LayoutSlots shownSlots() {
        return shown().slots();
    }

    long shownLocks() {
        Long own = shownSlots().ownLocks();
        return own != null ? own : setup().profileLocks();
    }
}
