package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode.Problem;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link SlotStore} together with {@link SlotLayoutList}. */
class SlotLayoutTest {

    private static final String MINING = "mining";

    private static SlotStore load(Path dir, SlotLayoutList list) {
        SlotStore store = new SlotStore(list);
        store.load(dir);
        return store;
    }

    private static SlotLayoutList list(Path dir) {
        return new SlotLayoutList(dir.resolve(SlotLayoutList.FILE_NAME));
    }

    private static SlotLayoutList listWithMining(Path dir, LayoutSlots slots) {
        SlotLayoutList list = list(dir);
        list.save(List.of(list.all().getFirst(), new SlotLayout(MINING, "Mining", slots)));
        AtomicFiles.awaitWrites();
        return list;
    }

    private static void save(SlotStore store, Path dir) {
        store.save(dir);
        AtomicFiles.awaitWrites();
    }

    @Test
    void oldFileIsTheDefaultLayout(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("slot_locks.json"), """
                { "version": 1, "locked": [0, 8], "binds": { "18": 2 } }
                """);
        SlotStore store = load(dir, list(dir));
        assertEquals(SlotLayout.DEFAULT_ID, store.activeId());
        assertEquals(Map.of(18, 2), store.bindings());
        assertTrue(store.isLocked(8));

        store.switchTo(MINING); // Does not exist, so nothing changes.
        assertEquals(Map.of(18, 2), store.bindings());
    }

    @Test
    void readsBindsFromTestVersions(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("slot_locks.json"), """
                { "version": 2, "layout": "default", "locked": [3], "layouts": { "default": { "binds": { "10": 1 } } } }
                """);
        SlotStore store = load(dir, list(dir));
        assertEquals(Map.of(10, 1), store.bindings());
        assertTrue(store.isLocked(3));
    }

    @Test
    void defaultLayoutIsPerProfileAndOthersAreTheSame(@TempDir Path dir) {
        Path apple = dir.resolve("apple");
        Path banana = dir.resolve("banana");
        SlotLayoutList list = listWithMining(dir, LayoutSlots.EMPTY.withOwnLocks(1L << 4));
        SlotStore store = load(apple, list);
        store.setBind(18, 2);
        store.toggleLock(1);
        store.switchTo(MINING);
        assertTrue(store.isLocked(4));
        assertFalse(store.isLocked(1));
        store.setBind(20, 5);
        store.toggleLock(6);
        save(store, apple);

        SlotStore other = load(banana, list(dir)); // As after a restart
        assertEquals(SlotLayout.DEFAULT_ID, other.activeId());
        assertTrue(other.bindings().isEmpty());
        assertFalse(other.isLocked(1));
        other.switchTo(MINING);
        assertEquals(Map.of(20, 5), other.bindings());
        assertTrue(other.isLocked(4));
        assertTrue(other.isLocked(6));

        SlotStore again = load(apple, list(dir));
        assertEquals(MINING, again.activeId());
        again.switchTo(SlotLayout.DEFAULT_ID);
        assertEquals(Map.of(18, 2), again.bindings());
        assertTrue(again.isLocked(1));
    }

    @Test
    void layoutsWithoutOwnLocksUseThoseOfTheProfile(@TempDir Path dir) {
        SlotLayoutList list = listWithMining(dir, LayoutSlots.EMPTY);
        SlotStore store = load(dir.resolve("apple"), list);
        store.switchTo(MINING);
        store.toggleLock(7);
        store.switchTo(SlotLayout.DEFAULT_ID);
        assertTrue(store.isLocked(7));

        SlotStore other = load(dir.resolve("banana"), list);
        other.switchTo(MINING);
        assertFalse(other.isLocked(7));
    }

    @Test
    void deletedLayoutFallsBackToTheDefaultOne(@TempDir Path dir) {
        SlotLayoutList list = listWithMining(dir, new LayoutSlots(Map.of(20, 5), null));
        SlotStore store = load(dir, list);
        store.setBind(18, 2);
        store.switchTo(MINING);
        save(store, dir);
        list.save(List.of());
        AtomicFiles.awaitWrites();

        SlotStore reader = load(dir, list(dir));
        assertEquals(SlotLayout.DEFAULT_ID, reader.activeId());
        assertEquals(Map.of(18, 2), reader.bindings());
    }

    @Test
    void ownLocksWithoutAnyLockedSlotStayTheirOwn(@TempDir Path dir) {
        listWithMining(dir, LayoutSlots.EMPTY.withOwnLocks(0L));
        SlotStore store = load(dir, list(dir));
        store.toggleLock(1);
        store.switchTo(MINING);
        assertFalse(store.isLocked(1));
    }

    @Test
    void ownLocksAreKeptWhileTheyAreNotUsed(@TempDir Path dir) {
        LayoutSlots unused = LayoutSlots.EMPTY.withOwnLocks(1L << 4).withOwnLocksUsed(false);
        listWithMining(dir, unused);
        SlotLayout read = list(dir).findById(MINING);
        assertNull(read.slots().ownLocks());
        assertEquals(1L << 4, read.slots().withOwnLocksUsed(true).ownLocks());
        assertEquals(0, SlotLayoutCode.read(SlotLayoutCode.of(read)).layout().slots().unusedLocks());

        SlotStore store = load(dir, list(dir));
        store.switchTo(MINING);
        assertFalse(store.isLocked(4));

        SlotSetup opened = setup(0, LayoutSlots.EMPTY, read).withSelectedId(MINING);
        assertFalse(opened.withOwnLocks(true).addsLocks(opened));
    }

    @Test
    void swapsBackWithTheLastSourceOfAHotbarSlot(@TempDir Path dir) {
        SlotStore store = load(dir, list(dir));
        store.setBind(18, 2);
        store.setBind(20, 2);
        assertEquals(18, store.getSourceBoundToHotbar(2));
        store.onSwapped(20);
        assertEquals(20, store.getSourceBoundToHotbar(2));

        store.setBind(20, 3);
        assertEquals(18, store.getSourceBoundToHotbar(2));
        assertEquals(20, store.getSourceBoundToHotbar(3));
    }

    @Test
    void findsLayoutsByNameAndOrder(@TempDir Path dir) {
        SlotLayoutList list = list(dir);
        assertEquals(1, list.all().size());
        assertEquals(SlotLayout.DEFAULT_ID, list.after(SlotLayout.DEFAULT_ID).id());

        listWithMining(dir, LayoutSlots.EMPTY);
        SlotLayoutList reader = list(dir);
        assertEquals(MINING, reader.findByName(" mining ").id());
        assertNull(reader.findByName("Farming"));
        assertEquals(MINING, reader.after(SlotLayout.DEFAULT_ID).id());
        assertEquals(SlotLayout.DEFAULT_ID, reader.after(MINING).id());
    }

    @Test
    void switchesByIslandAndBack(@TempDir Path dir) {
        SlotLayoutList list = list(dir);
        list.save(List.of(
                list.all().getFirst(),
                new SlotLayout(MINING, "Mining", new LayoutSlots(Map.of(20, 5), null), List.of("mining_3")),
                new SlotLayout("farming", "Farming", LayoutSlots.EMPTY)));
        AtomicFiles.awaitWrites();
        SlotStore store = load(dir, list);
        store.switchTo("farming");
        store.setIsland("mining_3");
        assertEquals(MINING, store.activeId());
        assertEquals(Map.of(20, 5), store.bindings());
        store.setIsland("hub");
        assertEquals("farming", store.activeId());

        // By hand it lasts until the next island, if either has to do with islands.
        store.switchTo(MINING);
        store.setIsland("dungeon");
        assertEquals("farming", store.activeId());
        store.setIsland("mining_3");
        store.switchTo(SlotLayout.DEFAULT_ID);
        assertEquals(SlotLayout.DEFAULT_ID, store.activeId());
        store.setIsland(null);
        assertEquals("farming", store.activeId());

        // The island can be known before the profile is loaded.
        save(store, dir);
        SlotStore reader = new SlotStore(list(dir));
        reader.setIsland("mining_3");
        reader.load(dir);
        assertEquals(MINING, reader.activeId());
        reader.setIsland("hub");
        assertEquals("farming", reader.activeId());
    }

    @Test
    void savingAppliesWhereLayoutsAreUsed(@TempDir Path dir) {
        SlotLayoutList list = listWithMining(dir, LayoutSlots.EMPTY);
        SlotStore store = load(dir, list);
        store.setIsland("mining_3");
        store.switchTo(MINING);
        assertEquals(MINING, store.everywhereId());
        // Now it is only for an island, so it is no longer for everywhere.
        SlotSetup opened = store.toSetup(null);
        store.apply(opened, opened
                .withNew(new SlotLayout("farming", "Farming", LayoutSlots.EMPTY))
                .withSelectedId(MINING)
                .withSelected(layout -> layout.withIslands(List.of("mining_3"))), true);
        assertEquals(MINING, store.activeId());
        assertEquals(SlotLayout.DEFAULT_ID, store.everywhereId());

        // What was picked by hand only stays if layouts are still used in the same places.
        store.switchTo(SlotLayout.DEFAULT_ID);
        SlotSetup same = store.toSetup(null);
        store.apply(same, same, true);
        assertEquals(SlotLayout.DEFAULT_ID, store.activeId());
        store.apply(same, same.withSelectedId(MINING)
                .withSelected(layout -> layout.withIslands(List.of("mining_3", "hub"))), true);
        assertEquals(MINING, store.activeId());

        store.switchTo("farming");
        SlotSetup withFarming = store.toSetup(null);
        store.apply(withFarming, withFarming.withoutSelected(), true); // Deleted while it is in use.
        assertEquals(MINING, store.activeId());
        AtomicFiles.awaitWrites();
    }

    @Test
    void savingOnAnotherProfileLeavesOutWhatIsOnlyForTheFirstOne(@TempDir Path dir) {
        SlotStore store = load(dir, listWithMining(dir, LayoutSlots.EMPTY));
        SlotSetup opened = store.toSetup(null);
        SlotSetup edited = opened.withLocks(1L << 4)
                .withSlots(slots -> slots.withBind(20, 1))
                .withSelectedId(MINING)
                .withSlots(slots -> slots.withBind(30, 2));
        assertEquals(edited.withProfilePartOf(opened), store.apply(opened, edited, false));
        assertFalse(store.isLocked(4));
        assertFalse(store.hasAnyBindings());
        store.switchTo(MINING);
        assertEquals(2, store.getBinding(30));
        AtomicFiles.awaitWrites();
    }

    @Test
    void oldChoiceForLinesOfTheHoveredSlotStillLoads() {
        assertEquals(SlotBindVisibility.ALWAYS,
                AtomicFiles.prettyGson().fromJson("\"HOVER_ONLY\"", SlotBindVisibility.class));
        assertEquals("\"ALWAYS\"", AtomicFiles.prettyGson().toJson(SlotBindVisibility.ALWAYS));
    }

    private static SlotLayoutList listWithIslandLayout(Path dir) {
        SlotLayoutList list = list(dir);
        list.save(List.of(
                list.all().getFirst(),
                new SlotLayout(MINING, "Mining", LayoutSlots.EMPTY.withOwnLocks(1L << 4), List.of("mining_3")),
                new SlotLayout("farming", "Farming", LayoutSlots.EMPTY)));
        AtomicFiles.awaitWrites();
        return list;
    }

    @Test
    void islandLayoutIsUsedOnAProfileWithoutAFile(@TempDir Path dir) {
        SlotStore store = new SlotStore(listWithIslandLayout(dir));
        store.setIsland("mining_3");
        store.load(dir.resolve("new_profile"));
        assertEquals(MINING, store.activeId());
        assertTrue(store.isLocked(4));
    }

    @Test
    void tellsAboutSwitchesOnceTheProfileIsLoaded(@TempDir Path dir) {
        SlotStore store = new SlotStore(listWithIslandLayout(dir));
        store.setIsland("hub");
        store.load(dir);
        assertFalse(store.pollSwitched()); // The first one is not a switch.

        store.unload(); // A warp to another server
        store.setIsland("mining_3");
        assertFalse(store.pollSwitched());
        store.load(dir);
        assertTrue(store.pollSwitched());
        assertFalse(store.pollSwitched());

        store.unload(); // Another server of the same island
        store.load(dir);
        assertFalse(store.pollSwitched());

        store.switchTo("farming");
        store.markKnown();
        assertFalse(store.pollSwitched());
    }

    @Test
    void layoutPickedByHandStaysOnTheSameIsland(@TempDir Path dir) {
        SlotStore store = new SlotStore(listWithIslandLayout(dir));
        store.setIsland("mining_3");
        store.load(dir);
        store.switchTo("farming");
        store.unload();
        store.load(dir);
        assertEquals("farming", store.activeId());

        store.setIsland("hub");
        assertEquals(SlotLayout.DEFAULT_ID, store.activeId());
        store.setIsland("mining_3");
        assertEquals(MINING, store.activeId());

        // One for everywhere ends an earlier one that was only for the island.
        store.setIsland("hub");
        store.switchTo(MINING);
        store.switchTo("farming");
        store.setIsland("dungeon");
        assertEquals("farming", store.activeId());
    }

    @Test
    void savingALayoutWithoutItsIslandsChoosesItForEverywhere(@TempDir Path dir) {
        SlotLayoutList list = listWithIslandLayout(dir);
        SlotStore store = new SlotStore(list);
        store.setIsland("mining_3");
        store.load(dir);
        assertEquals(MINING, store.activeId());
        SlotSetup opened = store.toSetup(null);
        store.apply(opened, opened.withUse(LayoutUse.EVERYWHERE), true);
        save(store, dir);

        store.setIsland("hub");
        assertEquals(MINING, store.activeId());
        assertEquals(MINING, load(dir, list(dir)).activeId());
    }

    private static SlotSetup setup(long profileLocks, LayoutSlots defaultSlots, SlotLayout... others) {
        List<SlotLayout> layouts = new ArrayList<>(List.of(others));
        layouts.addFirst(new SlotLayout(SlotLayout.DEFAULT_ID, "Default", defaultSlots));
        return new SlotSetup(layouts, SlotLayout.DEFAULT_ID, SlotLayout.DEFAULT_ID, profileLocks, null);
    }

    @Test
    void onlyNewBindsCountAsAdded() {
        SlotLayout mining = new SlotLayout(MINING, "Mining", new LayoutSlots(Map.of(20, 5, 21, 6), null));
        SlotSetup opened = setup(0L, new LayoutSlots(Map.of(18, 2), null), mining);
        assertFalse(opened.addsBinds(opened));
        assertFalse(setup(0L, LayoutSlots.EMPTY, mining).addsBinds(opened));
        assertFalse(setup(0L, LayoutSlots.EMPTY).addsBinds(opened));
        assertFalse(opened.withNew(new SlotLayout("copy", "Copy", mining.slots())).addsBinds(opened));

        assertTrue(opened.withSlots(slots -> slots.withBind(18, 3)).addsBinds(opened));
        assertTrue(opened.withSlots(slots -> slots.withBind(20, 5)).addsBinds(opened)); // Only Mining had it.
        assertTrue(opened.withNew(new SlotLayout("new", "New", new LayoutSlots(Map.of(30, 1), null))).addsBinds(opened));
    }

    @Test
    void onlyNewLocksCountAsAdded() {
        SlotLayout mining = new SlotLayout(MINING, "Mining", LayoutSlots.EMPTY);
        SlotSetup opened = setup(0b11, LayoutSlots.EMPTY, mining);
        assertFalse(opened.withLocks(0b1).addsLocks(opened));
        SlotSetup withOwn = opened.withSelectedId(MINING).withOwnLocks(true);
        assertFalse(withOwn.addsLocks(opened)); // Starts empty.
        assertFalse(withOwn.withOwnLocks(false).addsLocks(withOwn));

        assertTrue(opened.withLocks(0b111).addsLocks(opened));
        SlotSetup locked = withOwn.withLocks(0b1);
        assertTrue(locked.addsLocks(opened)); // Also if the default layout has the same one.
        assertFalse(locked.withLocks(0).addsLocks(locked));
        assertFalse(locked.withNew(new SlotLayout("copy", "Copy", locked.selected().slots())).addsLocks(locked));
    }

    @Test
    void exactlyOneLayoutIsUsedEverywhere() {
        SlotSetup setup = setup(0, LayoutSlots.EMPTY,
                new SlotLayout(MINING, "Mining", LayoutSlots.EMPTY), new SlotLayout("b", "B", LayoutSlots.EMPTY));
        assertEquals(setup, setup.withUse(LayoutUse.OFF)); // Not the default one, or there would be none.
        assertEquals(setup, setup.withUse(LayoutUse.ISLANDS));

        SlotSetup mining = setup.withSelectedId(MINING).withUse(LayoutUse.EVERYWHERE);
        assertEquals(MINING, mining.everywhereId());
        assertEquals(LayoutUse.OFF, mining.useOf(mining.defaultLayout()));
        assertEquals("b", mining.withSelectedId("b").withUse(LayoutUse.EVERYWHERE).everywhereId());
        for (SlotSetup without : List.of(
                mining.withUse(LayoutUse.OFF), mining.withUse(LayoutUse.ISLANDS), mining.withoutSelected())) {
            assertEquals(SlotLayout.DEFAULT_ID, without.everywhereId());
        }
        assertFalse(mining.hasSameUses(setup));
        assertTrue(mining.withUse(LayoutUse.OFF).hasSameUses(setup));
    }

    @Test
    void islandsAreKeptWhileTheyAreNotUsed(@TempDir Path dir) {
        SlotSetup setup = setup(0, LayoutSlots.EMPTY,
                        new SlotLayout(MINING, "Mining", LayoutSlots.EMPTY, List.of("mining_3", "hub")),
                        new SlotLayout("b", "B", LayoutSlots.EMPTY))
                .withSelectedId(MINING);
        SlotSetup off = setup.withUse(LayoutUse.OFF);
        assertEquals(List.of(), off.selected().islands());
        assertEquals(setup, off.withUse(LayoutUse.ISLANDS));
        assertEquals(setup, setup.withUse(LayoutUse.EVERYWHERE).withUse(LayoutUse.ISLANDS));

        SlotLayoutList list = list(dir);
        list.save(off.layouts());
        AtomicFiles.awaitWrites();
        assertEquals(List.of("mining_3", "hub"), list(dir).findById(MINING).unusedIslands());
        assertEquals(List.of(), SlotLayoutCode.read(SlotLayoutCode.of(off.selected())).layout().unusedIslands());

        // Another layout has one of them by now.
        SlotSetup taken = off.withSelectedId("b").withSelected(layout -> layout.withIslands(List.of("hub")));
        assertEquals(List.of("mining_3"), taken.withSelectedId(MINING).withUse(LayoutUse.ISLANDS).selected().islands());
    }

    @Test
    void anotherProfileKeepsItsLocksAndDefaultLayout() {
        SlotSetup opened = setup(0b1, new LayoutSlots(Map.of(18, 2), null));
        SlotSetup edited = opened.withLocks(0b11).withSlots(slots -> slots.withBind(19, 3))
                .withNew(new SlotLayout(MINING, "Mining", new LayoutSlots(Map.of(20, 5), null)));
        SlotSetup saved = edited.withProfilePartOf(opened);
        assertEquals(0b1, saved.profileLocks());
        assertEquals(opened.defaultLayout(), saved.defaultLayout());
        assertEquals(edited.layouts().getLast(), saved.layouts().getLast());

        SlotSetup onlyNamed = opened.withNew(new SlotLayout(MINING, "Mining", LayoutSlots.EMPTY));
        assertEquals(onlyNamed, onlyNamed.withProfilePartOf(opened));
    }

    @Test
    void sharesLayoutsAsCodes() {
        SlotLayout shared = new SlotLayout(
                MINING, "Mining", new LayoutSlots(Map.of(20, 5), 1L << 4), List.of("mining_3"));
        String code = SlotLayoutCode.of(shared);
        assertTrue(code.startsWith("SBESLOT:v1:"));
        SlotLayout read = SlotLayoutCode.read("try this: " + code + " !").layout();
        assertFalse(read.id().equals(MINING));
        assertEquals(new SlotLayout(read.id(), "Mining", shared.slots(), shared.islands()), read);

        assertEquals(Problem.NO_CODE, SlotLayoutCode.read(null).problem());
        assertEquals(Problem.NO_CODE, SlotLayoutCode.read("SBEBTN:v1:abcd").problem());
        assertEquals(Problem.NEWER_VERSION, SlotLayoutCode.read("SBESLOT:v2:abcd").problem());
        assertEquals(Problem.UNREADABLE, SlotLayoutCode.read(code.substring(0, 40)).problem());
        assertEquals(Problem.UNREADABLE,
                SlotLayoutCode.read(ShareCode.pack("SBESLOT:", "[1]")).problem());
    }

    @Test
    void unreadableLayoutsAreKeptAndComeBack(@TempDir Path dir) throws IOException {
        SlotStore store = load(dir, listWithMining(dir, LayoutSlots.EMPTY.withOwnLocks(1L << 4)));
        store.switchTo(MINING);
        save(store, dir);
        Path file = dir.resolve(SlotLayoutList.FILE_NAME);
        Path backup = Files.move(file, dir.resolve("backup"));
        Files.createDirectory(file); // Exists, but reading it fails.

        SlotLayoutList list = list(dir);
        SlotStore withoutLayouts = load(dir, list);
        assertEquals(SlotLayout.DEFAULT_ID, withoutLayouts.activeId());
        assertTrue(list.isReadOnly());

        // Saving the editor meanwhile does not forget which layout the profile uses.
        SlotSetup setup = withoutLayouts.toSetup(null);
        withoutLayouts.apply(setup, setup, true);
        save(withoutLayouts, dir);
        Files.delete(file);
        Files.move(backup, file);
        SlotStore restarted = load(dir, list(dir));
        assertEquals(MINING, restarted.activeId());
        assertTrue(restarted.isLocked(4));
    }

    @Test
    void defaultLayoutCannotBeRenamed(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve(SlotLayoutList.FILE_NAME), """
                { "version": 1, "layouts": [{ "id": "a", "name": "Mining" }, { "id": "default", "name": "Dungeons" }] }
                """);
        SlotLayoutList list = list(dir);
        assertEquals(List.of("Mining", "Default"), list.all().stream().map(SlotLayout::name).toList());
        list.save(list.all().stream().map(layout -> layout.withName("Farming")).toList());
        assertEquals(List.of("Farming", "Default"), list.all().stream().map(SlotLayout::name).toList());
        AtomicFiles.awaitWrites();
    }

    @Test
    void unusableLayoutsAreLeftOut(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve(SlotLayoutList.FILE_NAME), """
                { "version": 1, "layouts": [
                  null, { "name": "No id" }, { "id": "next", "name": "Reserved" },
                  { "id": "a", "name": "", "binds": { "x": 1, "20": 3, "2": 2 } }, { "id": "a", "name": "Again" }
                ] }
                """);
        List<SlotLayout> all = list(dir).all();
        assertEquals(List.of(SlotLayout.DEFAULT_ID, "a"), all.stream().map(SlotLayout::id).toList());
        assertEquals(new SlotLayout("a", "a", new LayoutSlots(Map.of(20, 3), null)), all.getLast());

        Files.writeString(dir.resolve(SlotLayoutList.FILE_NAME), "{}");
        assertEquals(1, list(dir).all().size());
    }
}
