package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.DockTarget;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchor;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IslandScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ScreenScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowIn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowOn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.StoreData;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonStore;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ButtonEditorSessionTest {

    private static ButtonEditorSession newSession() {
        ButtonEditorSession session = new ButtonEditorSession(ButtonStore.createDefaultStoreData());
        assertNull(session.selected());
        session.select(session.activePreset().buttons().getFirst().id());
        return session;
    }

    @Test
    void presetMenusStaySeparateFromTheButtons() {
        ButtonEditorSession session = new ButtonEditorSession(ButtonStore.createDefaultStoreData());
        List<ShortcutButton> before = session.activePreset().buttons();
        session.select(before.getFirst().id());
        ShowIn inventory = new ShowIn(ScreenScope.PLAYER_INVENTORY_ONLY, List.of());
        session.setPresetShowIn(new ShowIn(ScreenScope.ONLY_IN, List.of(ButtonModel.MenuTitle.containing("Bazaar"))));
        assertEquals(before, session.activePreset().buttons());
        assertFalse(session.isSelectedHiddenByPreset());

        session.editSelected(button -> button.withShowIn(inventory));
        assertTrue(session.isSelectedHiddenByPreset());
        session.history().undo();
        session.afterHistoryStep();
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(ShowIn.EVERYWHERE, session.activePreset().showIn());
    }

    @Test
    void defaultMenusLeaveButtonsWithTheirOwnAlone() {
        ButtonEditorSession session = new ButtonEditorSession(ButtonStore.createDefaultStoreData());
        ShowIn bazaar = new ShowIn(ScreenScope.ONLY_IN, List.of(ButtonModel.MenuTitle.containing("Bazaar")));
        ShowIn inventory = new ShowIn(ScreenScope.PLAYER_INVENTORY_ONLY, List.of());
        String own = session.activePreset().buttons().getFirst().id();
        session.select(own);
        session.editSelected(button -> button.withShowIn(bazaar));
        session.setDefaultShowIn(inventory);

        assertTrue(session.hasSelectedCustomShowIn());
        assertFalse(session.isSelectedCustom()); // Only its menus differ, not its look.
        assertEquals(bazaar, session.selected().showIn());
        assertEquals(inventory, session.activePreset().buttons().getLast().showIn());

        session.resetSelectedShowIn();
        assertEquals(inventory, session.selected().showIn());
    }

    @Test
    void anIslandBelongsToOnePreset() {
        ButtonEditorSession session = new ButtonEditorSession(ButtonStore.createDefaultStoreData());
        String starter = session.activePreset().id();
        session.toggleIsland("garden");
        session.toggleIsland("hub");
        assertEquals(List.of("garden", "hub"), session.activePreset().areas());

        session.createPreset("Farming", List.of());
        StoreData before = session.data();
        session.toggleIsland("garden"); // Taken, so it has to be removed from the other preset first.
        assertSame(before, session.data());

        session.selectPreset(starter);
        session.toggleIsland("garden");
        assertNull(session.data().presetFor("garden"));
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(starter, session.data().presetFor("garden").id());

        session.duplicateActivePreset("Copy");
        assertEquals(List.of(), session.activePreset().areas());
        session.selectPreset(starter);
        session.deleteActivePreset();
        assertNull(session.data().presetFor("garden"));
    }

    @Test
    void buttonsKeepIslandsThatThePresetLoses() {
        ButtonEditorSession session = newSession();
        session.toggleIsland("garden");
        session.toggleIsland("hub");
        ShowOn onlyGarden = new ShowOn(IslandScope.ONLY_ON, List.of("garden"));
        session.editSelected(button -> button.withIslands(onlyGarden));
        assertTrue(session.isShownOnAnyIsland(session.selected()));

        session.toggleIsland("garden");
        assertEquals(onlyGarden, session.selected().islands());
        assertFalse(session.isShownOnAnyIsland(session.selected()));
        session.toggleIsland("garden");
        assertTrue(session.isShownOnAnyIsland(session.selected()));

        session.toggleIsland("garden");
        session.toggleIsland("hub"); // Without any islands, the preset is shown on all that are free.
        assertTrue(session.isShownOnAnyIsland(session.selected()));
    }

    @Test
    void notOnEveryIslandOfThePresetHidesAButton() {
        ButtonEditorSession session = newSession();
        session.editSelected(button -> button.withIslands(new ShowOn(IslandScope.NOT_ON, List.of("garden", "hub"))));
        assertTrue(session.isShownOnAnyIsland(session.selected()));
        session.toggleIsland("garden");
        assertFalse(session.isShownOnAnyIsland(session.selected()));
        session.toggleIsland("rift");
        assertTrue(session.isShownOnAnyIsland(session.selected()));
    }

    @Test
    void aPresetWithoutIslandsIsNotShownOnThoseOfOthers() {
        ButtonEditorSession session = newSession();
        String starter = session.activePreset().id();
        session.createPreset("Farming", List.of());
        session.toggleIsland("garden");
        StoreData data = session.data();
        assertFalse(data.isShownOn(data.findById(starter), "garden"));
        assertTrue(data.isShownOn(data.findById(starter), "hub"));
        assertTrue(data.isShownOn(session.activePreset(), "garden"));
        assertFalse(data.isShownOn(session.activePreset(), "hub"));
    }

    @Test
    void typingInOneFieldIsASingleUndoStep() {
        ButtonEditorSession session = newSession();
        String original = session.selected().label();

        session.editSelected("label", b -> b.withLabel("H"));
        session.editSelected("label", b -> b.withLabel("Ho"));
        session.editSelected("label", b -> b.withLabel("Home"));
        assertEquals("Home", session.selected().label());

        session.history().undo();
        session.afterHistoryStep();
        assertEquals(original, session.selected().label());
        assertFalse(session.history().canUndo());
    }

    @Test
    void unchangedFirstKeystrokeDoesNotSwallowTheUndoStep() {
        ButtonEditorSession session = newSession();
        String original = session.selected().label();

        session.editSelected("label", b -> b.withLabel(original));
        assertFalse(session.history().canUndo());

        session.editSelected("label", b -> b.withLabel("Changed"));
        assertTrue(session.history().canUndo());
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(original, session.selected().label());
    }

    @Test
    void undoStartsANewTypingRun() {
        ButtonEditorSession session = newSession();
        session.editSelected("label", b -> b.withLabel("A"));
        session.history().undo();
        session.afterHistoryStep();
        session.editSelected("label", b -> b.withLabel("B"));
        assertTrue(session.history().canUndo());
        assertFalse(session.history().canRedo());
    }

    @Test
    void onlyRealChangesCountAsUnsaved() {
        ButtonEditorSession session = newSession();
        session.clearSelection();
        session.select(session.activePreset().buttons().getLast().id());
        assertFalse(session.history().isDirty());

        session.nudgeSelected(1, 0);
        assertTrue(session.history().isDirty());
        session.history().undo();
        session.afterHistoryStep();
        assertFalse(session.history().isDirty());

        session.nudgeSelected(1, 0);
        session.nudgeSelected(-1, 0);
        assertFalse(session.history().isDirty());
    }

    @Test
    void wholeDragIsASingleUndoStep() {
        ButtonEditorSession session = newSession();
        StoreData before = session.data();
        String id = session.selected().id();

        session.beginLiveEdit();
        session.previewDrag(id, new Anchored(Anchor.TOP_LEFT, 1, 1));
        session.previewDrag(id, new Anchored(Anchor.TOP_LEFT, 9, 9));
        assertFalse(session.history().canUndo());
        session.commitLiveEdit();

        assertEquals(new Anchored(Anchor.TOP_LEFT, 9, 9), session.selected().placement());
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(before, session.data());
        assertFalse(session.history().canUndo());
    }

    @Test
    void duplicateSelectsTheCopyAndDeleteClearsSelection() {
        ButtonEditorSession session = newSession();
        String originalId = session.selected().id();
        int count = session.activePreset().buttons().size();

        session.duplicateSelected();
        String copyId = session.selected().id();
        assertNotEquals(originalId, copyId);
        assertEquals(count + 1, session.activePreset().buttons().size());

        session.deleteSelected();
        assertNull(session.selected());
        assertNull(session.findButton(copyId));
        assertEquals(count, session.activePreset().buttons().size());
    }

    @Test
    void presetsCanBeAddedCycledRenamedAndDeleted() {
        ButtonEditorSession session = newSession();
        session.createPreset("Second", List.of());
        assertTrue(session.activePreset().buttons().isEmpty());
        assertEquals("Second", session.activePreset().name());
        assertNull(session.selected());

        List<ShortcutButton> basic = ButtonStore.createStarterPreset().buttons();
        session.createPreset("Third", basic);
        assertEquals("Third", session.activePreset().name());
        assertEquals(basic, session.activePreset().buttons());
        assertEquals(3, session.data().presets().size());

        session.selectPreset(ButtonStore.STARTER_PRESET_ID);
        assertEquals(ButtonStore.STARTER_PRESET_ID, session.activePreset().id());

        session.renameActivePreset("Main");
        assertEquals("Main", session.presetDisplayName(ButtonStore.STARTER_PRESET_ID));

        session.deleteActivePreset();
        assertEquals("Second", session.activePreset().name());
        assertEquals(2, session.data().presets().size());
    }

    @Test
    void aRunOfNudgesIsASingleUndoStep() {
        ButtonEditorSession session = newSession();
        StoreData before = session.data();
        session.nudgeSelected(1, 0);
        session.nudgeSelected(1, 0);
        session.nudgeSelected(0, 5);
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(before, session.data());
        assertFalse(session.history().canUndo());

        // Selecting another button ends the run.
        session.nudgeSelected(1, 0);
        session.select(session.activePreset().buttons().getLast().id());
        session.nudgeSelected(1, 0);
        session.history().undo();
        session.afterHistoryStep();
        assertTrue(session.history().canUndo());
    }

    @Test
    void droppingOnAStripReordersItAsOneUndoStep() {
        ButtonEditorSession session = stripSession();
        StoreData before = session.data();
        session.select("a");

        session.beginLiveEdit();
        session.previewDrag("a", new Anchored(Anchor.TOP_LEFT, 40, -20));
        session.dropDocked("a", new DockTarget(DockEdge.TOP, 0, 2, 0, 0, 0, 0));
        session.commitLiveEdit();

        assertEquals(List.of(List.of("b", "c", "a")), topRows(session));
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(before, session.data());
        assertFalse(session.history().canUndo());
    }

    @Test
    void cancelledDragLeavesNoTrace() {
        ButtonEditorSession session = stripSession();
        StoreData before = session.data();
        session.beginLiveEdit();
        session.previewDrag("a", new Anchored(Anchor.TOP_LEFT, 40, -20));
        session.cancelLiveEdit();
        session.commitLiveEdit();
        assertEquals(before, session.data());
        assertFalse(session.history().canUndo());
    }

    @Test
    void steppersMoveWithinAndBetweenRows() {
        ButtonEditorSession session = stripSession();
        session.select("b");

        session.moveSelectedInRow(1);
        assertEquals(List.of(List.of("a", "c", "b")), topRows(session));

        session.moveSelectedToNextRow(true);
        assertEquals(List.of(List.of("a", "c"), List.of("b")), topRows(session));
        assertFalse(session.dockPosition("b").canMoveOutward());

        // Moving the only button of the inner row outward joins the next row instead of skipping it.
        session.select("a");
        session.moveSelectedToNextRow(true);
        session.select("c");
        session.moveSelectedToNextRow(true);
        assertEquals(1, topRows(session).size());
        assertEquals(3, topRows(session).getFirst().size());

        session.moveSelectedToNextRow(true);
        session.moveSelectedToNextRow(false);
        assertEquals(1, topRows(session).size());
    }

    @Test
    void addedAndDuplicatedButtonsGetTheirOwnPlaceInTheRow() {
        ButtonEditorSession session = stripSession();
        session.select("a");
        session.duplicateSelected();
        String copy = session.selected().id();
        session.addButtonAt(DockEdge.TOP, 0, "New");
        String added = session.selected().id();
        assertEquals(List.of(List.of("a", copy, "b", "c", added)), topRows(session));

        // Each is one undo step.
        session.history().undo();
        session.afterHistoryStep();
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(List.of(List.of("a", "b", "c")), topRows(session));
        assertFalse(session.history().canUndo());
    }

    @Test
    void buttonsCanBeAddedToAnyRow() {
        ButtonEditorSession session = stripSession();
        session.addButtonAt(DockEdge.TOP, 1, "New row");
        String second = session.selected().id();
        session.addButtonAt(DockEdge.LEFT, 0, "Other edge");
        assertEquals(new Docked(DockEdge.LEFT, 0, 0, 0, 0), session.selected().placement());
        assertEquals(List.of(List.of("a", "b", "c"), List.of(second)), topRows(session));

        session.history().undo();
        session.afterHistoryStep();
        session.history().undo();
        session.afterHistoryStep();
        assertFalse(session.history().canUndo());
    }

    @Test
    void newButtonsUseTheDefaultLookNotTheSelectedOne() {
        ButtonEditorSession session = stripSession();
        session.select("a");
        session.editSelected(b -> b.withStyle(ButtonStyle.TRANSPARENT).withSize(24));
        assertTrue(session.isSelectedCustom());
        session.addButtonAt(DockEdge.TOP, 0, "Docked");
        assertEquals(ButtonStyle.VANILLA, session.selected().style());
        assertEquals(20, session.selected().size());
        assertFalse(session.isSelectedCustom());

        session.setDefaultSize(26);
        Anchored place = new Anchored(Anchor.TOP_RIGHT, 12, 34);
        session.addFreeButton(place, "Free");
        assertEquals(26, session.selected().size());
        assertEquals(place, session.selected().placement());
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(4, session.activePreset().buttons().size());
    }

    @Test
    void changingTheDefaultLookKeepsCustomButtons() {
        ButtonEditorSession session = stripSession();
        session.select("a");
        session.editSelected(b -> b.withSize(30));
        StoreData before = session.data();

        session.setDefaultStyle(ButtonStyle.FLAT_DARK);
        session.setDefaultSize(22);
        session.setDefaultSize(22); // No change, so no undo step.
        // Only the size of "a" is custom, so its style still follows the default.
        assertEquals(ButtonStyle.FLAT_DARK, session.findButton("a").style());
        assertEquals(30, session.findButton("a").size());
        assertEquals(22, session.findButton("b").size());
        session.history().undo();
        session.afterHistoryStep();
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(before, session.data());

        session.resetSelectedLook();
        assertFalse(session.isSelectedCustom());
        assertEquals(20, session.findButton("a").size());
    }

    @Test
    void customColorsSurviveANewDefaultColor() {
        ButtonEditorSession session = stripSession();
        session.setDefaultStyle(ButtonStyle.COLOR);
        session.select("a");
        session.editSelected(b -> b.withColor(0x112233));
        assertTrue(session.isSelectedCustom());
        StoreData before = session.data();

        session.beginLiveEdit();
        session.previewDefaultColor(0xFF0000);
        session.previewDefaultColor(0x112233); // The same as a custom one, which must not follow along.
        session.previewDefaultColor(0x00FF00);
        session.commitLiveEdit();
        assertEquals(0x112233, session.findButton("a").color());
        assertEquals(0x00FF00, session.findButton("b").color());
        session.addButtonAt(DockEdge.TOP, 0, "New");
        assertEquals(0x00FF00, session.selected().color());
        session.history().undo();
        session.afterHistoryStep();
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(before, session.data());

        session.select("b");
        session.beginLiveEdit();
        session.previewSelectedColor(0x445566);
        assertEquals(0x445566, session.selected().color());
        session.cancelLiveEdit();
        assertEquals(before, session.data());

        // A color only counts while it is shown.
        session.select("a");
        session.setDefaultStyle(ButtonStyle.SLOT);
        assertFalse(session.isSelectedCustom());
    }

    @Test
    void aHiddenColorDoesNotComeBackWithANewDefaultStyle() {
        ButtonEditorSession session = stripSession();
        session.select("a");
        session.editSelected(b -> b.withStyle(ButtonStyle.COLOR).withColor(0xFF0000));
        session.editSelected(b -> b.withStyle(ButtonStyle.VANILLA));
        assertFalse(session.isSelectedCustom());

        session.setDefaultStyle(ButtonStyle.COLOR);
        assertFalse(session.isSelectedCustom());
        assertEquals(session.findButton("b").color(), session.findButton("a").color());

        // Choosing the same style again leaves a custom color alone.
        session.editSelected(b -> b.withColor(0x112233));
        session.setDefaultStyle(ButtonStyle.COLOR);
        assertEquals(0x112233, session.findButton("a").color());
    }

    @Test
    void resettingAllLooksIsOneUndoStep() {
        ButtonEditorSession session = stripSession();
        session.select("a");
        session.editSelected(b -> b.withSize(30));
        session.select("b");
        session.editSelected(b -> b.withStyle(ButtonStyle.TRANSPARENT));
        StoreData before = session.data();
        session.resetAllCustom();
        assertTrue(session.activePreset().buttons().stream().noneMatch(session.activePreset()::isCustom));
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(before, session.data());
    }

    @Test
    void pastingAStyleLeavesTheScopeAlone() {
        ButtonEditorSession session = stripSession();
        assertFalse(session.canPasteStyle());
        session.select("a");
        session.editSelected(b -> b.withStyle(ButtonStyle.SLOT).withSize(18)
                .withShowIn(new ShowIn(ScreenScope.PLAYER_INVENTORY_ONLY, List.of())));
        session.copyStyle();

        session.select("b");
        assertTrue(session.canPasteStyle());
        session.pasteStyle();
        assertEquals(ButtonStyle.SLOT, session.selected().style());
        assertEquals(18, session.selected().size());
        assertEquals(ScreenScope.ALL_CONTAINERS, session.selected().showIn().scope());
    }

    @Test
    void resettingANudgeRealignsTheButton() {
        ButtonEditorSession session = stripSession();
        session.select("b");
        session.nudgeSelected(3, -2);
        Docked nudged = (Docked) session.selected().placement();
        session.resetSelectedNudge();
        assertEquals(
                new Docked(nudged.edge(), nudged.group(), nudged.order(), 0, 0), session.selected().placement());
        session.history().undo();
        session.afterHistoryStep();
        assertEquals(nudged, session.selected().placement());
    }

    @Test
    void duplicatedPresetIsIndependent() {
        ButtonEditorSession session = stripSession();
        session.duplicateActivePreset("P Copy");
        assertEquals("P Copy", session.activePreset().name());
        session.setDefaultStyle(ButtonStyle.TRANSPARENT);

        session.selectPreset("p");
        assertEquals(ButtonStyle.VANILLA, session.findButton("a").style());
    }

    @Test
    void presetNamesStayUniqueAndShort() {
        ButtonEditorSession session = stripSession();
        session.duplicateActivePreset("P Copy");
        session.selectPreset("p");
        session.duplicateActivePreset("P Copy");
        assertEquals("P Copy 2", session.activePreset().name());

        session.renameActivePreset("p copy"); // Switching by name ignores case.
        assertEquals("p copy 2", session.activePreset().name());

        String longest = "x".repeat(ButtonModel.MAX_PRESET_NAME);
        session.createPreset(longest + " Copy", List.of());
        assertEquals(longest, session.activePreset().name());
        session.createPreset(longest, List.of());
        assertEquals("x".repeat(ButtonModel.MAX_PRESET_NAME - 2) + " 2", session.activePreset().name());
    }

    @Test
    void knowsWhichButtonsNoMenuShows() {
        ButtonEditorSession session = newSession();
        ShowIn nowhere = new ShowIn(ScreenScope.ONLY_IN, List.of());
        assertTrue(session.activePreset().isShownInAnyMenu(session.selected()));

        session.editSelected(button -> button.withShowIn(nowhere));
        assertFalse(session.activePreset().isShownInAnyMenu(session.selected()));
        assertFalse(session.isSelectedHiddenByPreset()); // It is the button itself.

        session.editSelected(button -> button.withShowIn(ShowIn.EVERYWHERE));
        session.setPresetShowIn(nowhere);
        assertFalse(session.activePreset().isShownInAnyMenu(session.selected()));
        assertTrue(session.isSelectedHiddenByPreset());
    }

    @Test
    void knowsWhenThePresetLeavesOutSomeMenus() {
        ButtonEditorSession session = newSession();
        ShowIn inventory = new ShowIn(ScreenScope.PLAYER_INVENTORY_ONLY, List.of());
        assertFalse(session.isSelectedLimitedByPreset());

        session.setPresetShowIn(inventory);
        assertTrue(session.isSelectedLimitedByPreset());
        assertFalse(session.isSelectedHiddenByPreset()); // It still shows in the inventory.

        session.editSelected(button -> button.withShowIn(inventory));
        assertFalse(session.isSelectedLimitedByPreset());
    }

    @Test
    void comparesTheMenusOfPresetAndButton() {
        ShowIn inventory = new ShowIn(ScreenScope.PLAYER_INVENTORY_ONLY, List.of());
        ShowIn onlyInventoryByName = onlyIn("Inventory");
        assertFalse(ShowIn.EVERYWHERE.leavesOutSomeOf(onlyIn("Bazaar")));
        assertFalse(inventory.leavesOutSomeOf(onlyInventoryByName));
        assertFalse(onlyInventoryByName.leavesOutSomeOf(inventory));
        assertTrue(onlyIn("Bazaar").leavesOutSomeOf(ShowIn.EVERYWHERE));
        assertTrue(onlyIn("Bazaar").leavesOutSomeOf(onlyIn("Bazaar", "Wardrobe")));
        assertFalse(onlyIn("Bazaar", "Wardrobe").leavesOutSomeOf(onlyIn("Bazaar")));

        ShowIn exactlyChest = new ShowIn(ScreenScope.ONLY_IN, List.of(ButtonModel.MenuTitle.exactly("Chest")));
        assertTrue(exactlyChest.leavesOutSomeOf(onlyIn("Chest"))); // Such as Ender Chest.
        assertFalse(onlyIn("Chest").leavesOutSomeOf(exactlyChest));
        assertFalse(exactlyChest.leavesOutSomeOf(exactlyChest));

        ShowIn notBazaar = new ShowIn(ScreenScope.NOT_IN, onlyIn("Bazaar").menus());
        assertTrue(notBazaar.leavesOutSomeOf(ShowIn.EVERYWHERE));
        assertFalse(notBazaar.leavesOutSomeOf(notBazaar));
        assertFalse(notBazaar.leavesOutSomeOf(onlyIn("Wardrobe")));
    }

    private static ShowIn onlyIn(String... titles) {
        return new ShowIn(ScreenScope.ONLY_IN, Stream.of(titles).map(ButtonModel.MenuTitle::containing).toList());
    }

    @Test
    void anIslandIsOnlyKeptOnce() {
        assertEquals(List.of("hub", "garden"),
                new ShowOn(IslandScope.ONLY_ON, List.of("hub", "garden", "hub")).islands());
    }

    @Test
    void typingAPresetNameIsOneUndoStepAndNeverBlank() {
        ButtonEditorSession session = stripSession();
        session.renameActivePreset("D");
        session.renameActivePreset("");
        session.renameActivePreset("Dungeons ");
        assertEquals("Dungeons", session.activePreset().name());

        session.history().undo();
        session.afterHistoryStep();
        assertEquals("P", session.activePreset().name());
        assertFalse(session.history().canUndo());
    }

    @Test
    void dockingToAnotherEdgeKeepsTheNudgeOfOtherButtons() {
        ButtonEditorSession session = stripSession();
        session.select("b");
        session.nudgeSelected(3, 0);
        session.select("a");
        session.dockSelected(DockEdge.LEFT);
        assertEquals(new Docked(DockEdge.LEFT, 0, 0, 0, 0), session.selected().placement());

        session.dockSelected(DockEdge.TOP);
        assertEquals(List.of(List.of("b", "c", "a")), topRows(session));
        assertEquals(new Docked(DockEdge.TOP, 0, 0, 3, 0), session.findButton("b").placement());
    }

    /** Buttons a, b and c in one row on the top edge, with a gap and a tie in their saved order. */
    private static ButtonEditorSession stripSession() {
        Preset preset = new Preset("p", "P", List.of(), List.of(
                docked("a", 0), docked("b", 4), docked("c", 4)));
        return new ButtonEditorSession(new StoreData(1, "p", List.of(preset)));
    }

    private static ShortcutButton docked(String id, int order) {
        return new ShortcutButton(
                id, id, new Docked(DockEdge.TOP, 0, order, 0, 0), 20, null, null, null, Map.of());
    }

    private static List<List<String>> topRows(ButtonEditorSession session) {
        return ButtonLayout.dockRows(session.activePreset().buttons(), DockEdge.TOP).stream()
                .map(row -> row.stream().map(ShortcutButton::id).toList())
                .toList();
    }
}
