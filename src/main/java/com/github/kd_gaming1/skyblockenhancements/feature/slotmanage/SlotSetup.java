package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Everything the slot editor can change.
 *
 * @param layouts always has the default one
 * @param selectedId the layout that is shown and edited
 * @param everywhereId see {@link LayoutUse#EVERYWHERE}. The default layout if that one is gone or for islands now
 * @param profileLocks a bit for each locked slot of the SkyBlock profile, for all layouts without locks of their own
 */
public record SlotSetup(
        List<SlotLayout> layouts, String selectedId, String everywhereId, long profileLocks, SlotLook look) {

    public SlotSetup {
        layouts = List.copyOf(layouts);
        String everywhere = everywhereId;
        if (layouts.stream().noneMatch(layout -> layout.id().equals(everywhere) && layout.islands().isEmpty())) {
            everywhereId = SlotLayout.DEFAULT_ID;
        }
    }

    public SlotLayout selected() {
        return layouts.stream()
                .filter(layout -> layout.id().equals(selectedId))
                .findFirst()
                .orElseGet(layouts::getFirst);
    }

    SlotLayout defaultLayout() {
        return layouts.stream().filter(SlotLayout::isDefault).findFirst().orElseThrow();
    }

    /** The locks of the active layout, wherever they are from. */
    public long locks() {
        Long own = selected().slots().ownLocks();
        return own != null ? own : profileLocks;
    }

    public SlotSetup withSelectedId(String id) {
        return new SlotSetup(layouts, id, everywhereId, profileLocks, look);
    }

    public SlotSetup withLook(SlotLook changed) {
        return new SlotSetup(layouts, selectedId, everywhereId, profileLocks, changed);
    }

    public SlotSetup withSelected(UnaryOperator<SlotLayout> change) {
        String id = selected().id();
        List<SlotLayout> changed = layouts.stream()
                .map(layout -> layout.id().equals(id) ? change.apply(layout) : layout)
                .toList();
        return new SlotSetup(changed, selectedId, everywhereId, profileLocks, look);
    }

    public SlotSetup withSlots(UnaryOperator<LayoutSlots> change) {
        return withSelected(layout -> layout.withSlots(change.apply(layout.slots())));
    }

    /** Changes the locks of the profile if the active layout uses those. */
    public SlotSetup withLocks(long locks) {
        return selected().slots().ownLocks() != null
                ? withSlots(slots -> slots.withOwnLocks(locks))
                : new SlotSetup(layouts, selectedId, everywhereId, locks, look);
    }

    /**
     * Locks of its own start without any locked slot, and are kept while they are not used. The default layout cannot
     * have any, as it already is only for the profile.
     */
    public SlotSetup withOwnLocks(boolean own) {
        return selected().isDefault() ? this : withSlots(slots -> slots.withOwnLocksUsed(own));
    }

    /** Adds a layout after the active one, and makes it the active one. */
    public SlotSetup withNew(SlotLayout added) {
        List<SlotLayout> changed = new ArrayList<>(layouts);
        changed.add(layouts.indexOf(selected()) + 1, added);
        return new SlotSetup(changed, added.id(), everywhereId, profileLocks, look);
    }

    /** Does nothing for the default layout. */
    public SlotSetup withoutSelected() {
        if (selected().isDefault()) {
            return this;
        }
        List<SlotLayout> changed = new ArrayList<>(layouts);
        int index = layouts.indexOf(selected());
        changed.remove(index);
        return new SlotSetup(
                changed, changed.get(Math.max(0, index - 1)).id(), everywhereId, profileLocks, look);
    }

    // ── Where layouts are used ─────────────────────────────────────────────────

    public LayoutUse useOf(SlotLayout layout) {
        if (layout.id().equals(everywhereId)) {
            return LayoutUse.EVERYWHERE;
        }
        return layout.islands().isEmpty() ? LayoutUse.OFF : LayoutUse.ISLANDS;
    }

    /**
     * Changes where the selected layout is used. The default one is used everywhere if no other one is, so it can only
     * be turned off by choosing another one for that. A layout for islands gets those it had before, unless they are
     * used by now, so it can still be without any after this.
     */
    public SlotSetup withUse(LayoutUse use) {
        SlotLayout layout = selected();
        if (use == useOf(layout) || layout.isDefault() && use != LayoutUse.EVERYWHERE) {
            return this;
        }
        String everywhere = use == LayoutUse.EVERYWHERE
                ? layout.id()
                : layout.id().equals(everywhereId) ? SlotLayout.DEFAULT_ID : everywhereId;
        SlotLayout changed = layout;
        if (use == LayoutUse.ISLANDS) {
            List<String> free = layout.unusedIslands().stream().filter(island -> layoutFor(island) == null).toList();
            changed = layout.withIslands(free).withUnusedIslands(List.of());
        } else if (!layout.islands().isEmpty()) {
            changed = layout.withIslands(List.of()).withUnusedIslands(layout.islands());
        }
        SlotLayout result = changed;
        return new SlotSetup(withSelected(l -> result).layouts, selectedId, everywhere, profileLocks, look);
    }

    /** The layout that is switched to on this island, or null. */
    public SlotLayout layoutFor(String island) {
        return layouts.stream().filter(layout -> layout.islands().contains(island)).findFirst().orElse(null);
    }

    /** Whether every layout is still used in the same places. */
    boolean hasSameUses(SlotSetup other) {
        return everywhereId.equals(other.everywhereId) && islandsById().equals(other.islandsById());
    }

    private Map<String, List<String>> islandsById() {
        return layouts.stream()
                .filter(layout -> !layout.islands().isEmpty())
                .collect(Collectors.toMap(SlotLayout::id, SlotLayout::islands));
    }

    // ── For saving ─────────────────────────────────────────────────────────────

    /**
     * With what is only for the SkyBlock profile from {@code other}: its locks, what is in the default layout, and
     * which layout is used everywhere.
     */
    SlotSetup withProfilePartOf(SlotSetup other) {
        LayoutSlots defaultSlots = other.defaultLayout().slots();
        List<SlotLayout> changed = layouts.stream()
                .map(layout -> layout.isDefault() ? layout.withSlots(defaultSlots) : layout)
                .toList();
        return new SlotSetup(changed, selectedId, other.everywhereId, other.profileLocks, look);
    }

    /** Whether a layout has a bind it did not have in {@code opened}. Copying a layout adds none. */
    boolean addsBinds(SlotSetup opened) {
        return layouts.stream().anyMatch(layout -> opened.originsOf(layout).noneMatch(
                old -> old.slots().binds().entrySet().containsAll(layout.slots().binds().entrySet())));
    }

    /** Like {@link #addsBinds}, for the locks of the profile and those of each layout. Using kept ones adds none. */
    boolean addsLocks(SlotSetup opened) {
        return addsLocks(opened.profileLocks, profileLocks)
                || layouts.stream().anyMatch(layout -> opened.originsOf(layout).allMatch(
                        old -> addsLocks(ownLocksOf(old) | old.slots().unusedLocks(), ownLocksOf(layout))));
    }

    private static long ownLocksOf(SlotLayout layout) {
        Long own = layout.slots().ownLocks();
        return own != null ? own : 0;
    }

    private static boolean addsLocks(long before, long after) {
        return (after & ~before) != 0;
    }

    /** The same layout in here, or all of them for a new one, which can be a copy of any. */
    private Stream<SlotLayout> originsOf(SlotLayout layout) {
        List<SlotLayout> same = layouts.stream().filter(old -> old.id().equals(layout.id())).toList();
        return (same.isEmpty() ? layouts : same).stream();
    }
}
