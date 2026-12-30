package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LayoutSlots;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LayoutUse;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LockCornerPosition;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LockedDropMode;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotBindLineStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotBindVisibility;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLineShape;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLook;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotSetup;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SlotEditorSessionTest {

    private static final SlotLook LOOK = new SlotLook(
            LockedDropMode.NEVER, LockCornerPosition.TOP_LEFT, false, 0xFF5555, SlotBindVisibility.ALWAYS,
            SlotBindVisibility.ALWAYS, false, new SlotLineShape(SlotBindLineStyle.STRAIGHT, 1, false, 4), false, false, 0, 0,
            0, true);

    private final SlotEditorSession session = new SlotEditorSession(
            new SlotSetup(
                    List.of(
                            new SlotLayout(SlotLayout.DEFAULT_ID, "Dungeons", new LayoutSlots(Map.of(18, 2), null)),
                            new SlotLayout("b", "Mining", LayoutSlots.EMPTY)),
                    SlotLayout.DEFAULT_ID, SlotLayout.DEFAULT_ID, 0b1, LOOK),
            number -> "Layout " + number);

    private Map<Integer, Integer> binds() {
        return session.setup().selected().slots().binds();
    }

    @Test
    void bindsInEitherOrderButOnlyWithTheHotbar() {
        assertTrue(session.bind(20, 3));
        assertTrue(session.bind(4, 21));
        assertFalse(session.bind(20, 21));
        assertFalse(session.bind(1, 2));
        assertEquals(Map.of(18, 2, 20, 3, 21, 4), binds());

        assertTrue(session.unbind(2));
        assertFalse(session.unbind(2));
        assertEquals(Map.of(20, 3, 21, 4), binds());
        session.history().undo();
        assertEquals(3, binds().size());
    }

    @Test
    void profileLocksChangeForAllLayoutsAndOwnOnesDoNot() {
        assertTrue(session.toggleLock(5));
        session.edit(setup -> setup.withOwnLocks(true)); // Not for the default layout.
        assertNull(session.setup().selected().slots().ownLocks());
        session.edit(setup -> setup.withSelectedId("b"));
        assertEquals(0b100001, session.setup().locks());

        session.edit(setup -> setup.withOwnLocks(true));
        assertEquals(0, session.setup().locks()); // Starts empty.
        assertTrue(session.toggleLock(3));
        session.edit(setup -> setup.withOwnLocks(true)); // Choosing it again keeps them.
        assertEquals(0b1000, session.setup().locks());
        assertEquals(0b100001, session.setup().profileLocks());

        session.edit(setup -> setup.withOwnLocks(false));
        assertEquals(0b100001, session.setup().locks());
        assertTrue(session.bind(20, 3)); // Other changes do not lose the own ones, which are only not used.
        session.edit(setup -> setup.withOwnLocks(true));
        assertEquals(0b1000, session.setup().locks());
    }

    @Test
    void newLayoutIsEmptyAndOnlyAddedWithCreate() {
        session.startDraft();
        assertEquals("Layout 3", session.draftDefaultName());
        assertEquals(LayoutSlots.EMPTY, session.shownSlots());
        assertEquals(0b1, session.shownLocks());
        session.nameDraft("Farming");
        session.setDraftOwnLocks(true);
        assertEquals(0, session.shownLocks());
        session.discardDraft();
        assertEquals(2, session.setup().layouts().size());
        assertFalse(session.hasUnsavedChanges());

        session.startDraft();
        session.setDraftOwnLocks(true);
        session.createDraft();
        SlotLayout added = session.setup().selected();
        assertEquals("Layout 3", added.name());
        assertTrue(added.slots().binds().isEmpty());
        assertEquals(0L, added.slots().ownLocks());
        assertEquals(List.of("Dungeons", "Layout 3", "Mining"),
                session.setup().layouts().stream().map(SlotLayout::name).toList());
    }

    @Test
    void newLayoutIsUsedWhereItSays() {
        session.startDraft();
        session.createDraft();
        assertEquals(LayoutUse.EVERYWHERE, session.shownUse());
        assertEquals(session.setup().selectedId(), session.setup().everywhereId());
        session.history().undo(); // One step
        assertEquals(SlotLayout.DEFAULT_ID, session.setup().everywhereId());

        session.startDraft();
        session.setUse(LayoutUse.ISLANDS);
        session.toggleIsland("hub");
        assertEquals(List.of("hub"), session.shownIslands());
        assertNull(session.setup().layoutFor("hub"));
        session.createDraft();
        assertEquals(LayoutUse.ISLANDS, session.shownUse());
        assertEquals(session.setup().selected(), session.setup().layoutFor("hub"));

        session.startDraft();
        session.setUse(LayoutUse.ISLANDS);
        session.toggleIsland("dungeon");
        session.setUse(LayoutUse.OFF);
        session.createDraft();
        assertEquals(LayoutUse.OFF, session.shownUse());
        assertNull(session.setup().layoutFor("dungeon"));
    }

    @Test
    void staysForIslandsWithoutAny() {
        session.edit(setup -> setup.withSelectedId("b"));
        session.setUse(LayoutUse.ISLANDS);
        assertEquals(LayoutUse.ISLANDS, session.shownUse());
        assertFalse(session.hasUnsavedChanges());
        session.toggleIsland("hub");
        session.toggleIsland("hub");
        assertEquals(LayoutUse.ISLANDS, session.shownUse());
        session.setUse(LayoutUse.EVERYWHERE);
        assertEquals(LayoutUse.EVERYWHERE, session.shownUse());
        session.setUse(LayoutUse.ISLANDS);
        session.setUse(LayoutUse.OFF);
        assertEquals(LayoutUse.OFF, session.shownUse());
    }

    @Test
    void lookingAtAnotherLayoutIsNotAnUnsavedChange() {
        session.edit(setup -> setup.withSelectedId("b"));
        assertFalse(session.hasUnsavedChanges());
        assertEquals("b", session.finished().selectedId());
        session.bind(20, 3);
        assertTrue(session.hasUnsavedChanges());
    }

    @Test
    void duplicatesAndDeletesLayouts() {
        session.duplicate("Dungeons Copy");
        SlotLayout copy = session.setup().selected();
        assertNotEquals(SlotLayout.DEFAULT_ID, copy.id());
        assertEquals(Map.of(18, 2), copy.slots().binds());
        assertNull(copy.slots().ownLocks());

        session.edit(SlotSetup::withoutSelected);
        assertEquals(SlotLayout.DEFAULT_ID, session.setup().selectedId());
        session.edit(SlotSetup::withoutSelected); // The default one stays.
        assertEquals(2, session.setup().layouts().size());
    }

    @Test
    void importedLayoutDoesNotTakeIslandsFromOthers() {
        session.edit(setup -> setup.withSelectedId("b"));
        session.toggleIsland("hub");
        assertEquals("b", session.setup().layoutFor("hub").id());

        session.importLayout(new SlotLayout("c", " §aMine\n", LayoutSlots.EMPTY, List.of("hub", "dungeon")));
        SlotLayout imported = session.setup().selected();
        assertEquals(List.of("dungeon"), imported.islands());
        assertFalse(imported.name().contains("§") || imported.name().contains("\n"));
        session.importLayout(new SlotLayout("d", "", LayoutSlots.EMPTY));
        assertEquals("Layout 4", session.setup().selected().name());
    }

    @Test
    void everyLayoutHasItsOwnName() {
        session.duplicate("mining"); // Switching by name ignores case.
        assertEquals("mining 2", session.setup().selected().name());
        session.importLayout(new SlotLayout("c", "Mining", LayoutSlots.EMPTY));
        assertEquals("Mining 3", session.setup().selected().name());
        session.startDraft();
        session.nameDraft(" Mining ");
        session.createDraft();
        assertEquals("Mining 4", session.setup().selected().name());

        session.rename("Dungeons");
        assertEquals("Dungeons 2", session.setup().selected().name());
        session.rename("Dungeons Solo");
        assertEquals("Dungeons Solo", session.setup().selected().name());
        session.rename("Dungeons Solo"); // Its own name is not taken.
        assertEquals("Dungeons Solo", session.setup().selected().name());

        String longest = "x".repeat(SlotLayout.MAX_NAME);
        session.duplicate(longest);
        session.duplicate(longest);
        assertEquals("x".repeat(SlotLayout.MAX_NAME - 2) + " 2", session.setup().selected().name());
    }

    @Test
    void sameNamesFromBeforeAreFixedWhenSaved() {
        SlotEditorSession old = new SlotEditorSession(
                new SlotSetup(
                        List.of(
                                new SlotLayout(SlotLayout.DEFAULT_ID, "Default", LayoutSlots.EMPTY),
                                new SlotLayout("a", "Mining", LayoutSlots.EMPTY),
                                new SlotLayout("b", "Mining", LayoutSlots.EMPTY)),
                        SlotLayout.DEFAULT_ID, SlotLayout.DEFAULT_ID, 0, LOOK),
                number -> "Layout " + number);
        assertEquals(3, old.finished().layouts().stream().map(SlotLayout::name).distinct().count());
    }

    @Test
    void layoutsWithoutANameGetOneWhenSaved() {
        session.edit(setup -> setup.withSelectedId("b"));
        session.rename("");
        session.rename("  ");
        SlotSetup finished = session.finished();
        assertEquals("b", finished.selectedId());
        assertEquals("Layout 2", finished.selected().name());

        session.history().undo(); // All typing is one step.
        assertEquals("Mining", session.setup().selected().name());
    }

    @Test
    void defaultLayoutKeepsItsName() {
        session.rename("Farming");
        assertEquals("Dungeons", session.setup().selected().name());
        assertFalse(session.hasUnsavedChanges());
    }
}
