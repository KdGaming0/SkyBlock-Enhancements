package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorSession;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IslandScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowOn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.StoreData;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Which preset {@link ButtonStore} shows on SkyBlock islands, and which one stays the normal one. */
class IslandPresetTest {

    @TempDir
    Path tempDir;

    private ButtonStore store;

    @BeforeEach
    void createPresets() {
        store = new ButtonStore(tempDir.resolve("inventory_buttons.json"));
        store.setData(new StoreData(1, "main", List.of(
                new Preset("main", "Main", List.of(), List.of()),
                new Preset("farming", "Farming", List.of("garden"), List.of()),
                new Preset("other", "Other", List.of(), List.of()))));
    }

    @AfterEach
    void finishWrites() {
        AtomicFiles.awaitWrites();
    }

    private void assertShown(String shown, String normal) {
        assertEquals(shown, store.getActivePreset().id());
        assertEquals(normal, store.getData().activePresetId());
    }

    /** Saves edits from an editor that was opened just now. */
    private void save(StoreData edited) {
        store.saveEdited(edited, store.dataToEdit().activePresetId());
    }

    private void save(ButtonEditorSession session) {
        store.saveEdited(session.data(), session.openedPresetId());
    }

    private ButtonEditorSession openEditor() {
        return new ButtonEditorSession(store.dataToEdit());
    }

    @Test
    void showsThePresetOfTheIslandAndThenTheNormalOne() {
        long revision = store.getRevision();
        store.setIsland("garden");
        assertShown("farming", "main");
        assertNotEquals(revision, store.getRevision());
        store.setIsland("hub");
        assertShown("main", "main");
        store.setIsland("garden");
        store.setIsland(null);
        assertShown("main", "main");
    }

    @Test
    void switchingByHandLastsUntilLeavingTheIsland() {
        store.setIsland("garden");
        store.switchPreset("other");
        assertShown("other", "main");
        store.setIsland("garden"); // Another server of the same island.
        assertShown("other", "main");
        store.setIsland("hub");
        assertShown("main", "main");
        store.setIsland("garden");
        assertShown("farming", "main");
    }

    @Test
    void switchingByHandElsewhereChangesTheNormalPreset() {
        store.setIsland("hub");
        store.switchPreset("other");
        assertShown("other", "other");
        store.setIsland("garden");
        store.setIsland(null);
        assertShown("other", "other");
    }

    @Test
    void theEditorOpensOnTheShownPresetWithoutMakingItTheNormalOne() {
        store.setIsland("garden");
        StoreData edited = store.dataToEdit();
        assertEquals("farming", edited.activePresetId());
        save(edited);
        assertShown("farming", "main");

        save(store.dataToEdit().withIsland("garden", null));
        assertShown("main", "main");
    }

    @Test
    void choosingAnIslandInTheEditorKeepsTheNormalPreset() {
        store.setIsland("hub");
        save(store.dataToEdit().withActivePreset("other").withIsland("rift", "other"));
        assertShown("main", "main");
        save(store.dataToEdit().withActivePreset("other").withIsland("hub", "other"));
        assertShown("other", "main");
        save(store.dataToEdit().withIsland("hub", "farming"));
        assertShown("farming", "main");
    }

    @Test
    void switchingInTheEditorWorksLikeSwitchingByHand() {
        save(store.dataToEdit().withActivePreset("other"));
        assertShown("other", "other");
        store.setIsland("garden");
        save(store.dataToEdit().withActivePreset("main"));
        assertShown("main", "other");
        save(store.dataToEdit());
        assertShown("main", "other");
        store.setIsland("hub");
        assertShown("other", "other");
    }

    @Test
    void theEditorKnowsWhereAPresetWithoutIslandsIsShown() {
        ButtonEditorSession elsewhere = openEditor();
        assertEquals(List.of("garden"), elsewhere.data().islandsWithPreset());
        elsewhere.selectPreset("other");
        assertEquals("other", store.normalAfterSaving(elsewhere.data(), elsewhere.openedPresetId()).id());

        store.setIsland("garden");
        ButtonEditorSession onGarden = openEditor();
        onGarden.selectPreset("other"); // Only switched to by hand there.
        assertEquals("main", store.normalAfterSaving(onGarden.data(), onGarden.openedPresetId()).id());
    }

    @Test
    void deletingTheNormalPresetPrefersOneWithoutIslands() {
        List<Preset> remaining = store.getData().presets().subList(1, 3);
        save(store.dataToEdit().withPresets("farming", remaining));
        assertShown("other", "other");
    }

    @Test
    void deletingTheIslandsPresetShowsTheNormalOne() {
        store.setIsland("garden");
        List<Preset> remaining = List.of(store.getData().presets().getFirst(), store.getData().presets().getLast());
        save(store.dataToEdit().withPresets("main", remaining));
        assertShown("main", "main");
    }

    @Test
    void aPresetWithIslandsIsNotShownElsewhereEvenIfItWasTheNormalOne() {
        save(store.dataToEdit().withIsland("hub", "main"));
        assertShown("other", "other");
        store.setIsland("hub");
        assertShown("main", "other");
        store.setIsland("rift");
        assertShown("other", "other");

        // A file from before this was a rule.
        store.setData(store.getData().withActivePreset("main"));
        assertEquals("other", store.getActivePreset().id());
    }

    @Test
    void showsNothingElsewhereIfEveryPresetHasIslands() {
        save(store.dataToEdit().withIsland("hub", "main").withIsland("rift", "other"));
        assertNull(store.getActivePreset());
        assertNull(store.visiblePreset());
        assertEquals("main", store.dataToEdit().activePresetId());
        store.setIsland("garden");
        assertEquals("farming", store.visiblePreset().id());
    }

    @Test
    void switchingToAPresetWithIslandsElsewhereDoesNotLast() {
        store.setIsland("hub");
        store.switchPreset("farming");
        assertShown("farming", "main");
        store.switchPreset("main");
        assertShown("main", "main");
        store.switchPreset("farming");
        store.setIsland("rift");
        assertShown("main", "main");
    }

    @Test
    void savingKeepsAPresetSwitchedToByHand() {
        store.setIsland("hub");
        store.switchPreset("farming");
        ButtonEditorSession session = openEditor();
        session.renameActivePreset("Crops");
        save(session);
        assertShown("farming", "main");
        assertEquals("Crops", store.getActivePreset().name());

        // Editing the preset of another island does not switch to it.
        save(store.dataToEdit().withActivePreset("other").withIsland("rift", "other"));
        assertShown("farming", "main");
        store.setIsland("rift");
        assertShown("other", "main");
    }

    @Test
    void deletingAPresetSwitchedToByHandShowsTheOneOfTheIsland() {
        store.setIsland("garden");
        store.switchPreset("other");
        ButtonEditorSession session = openEditor();
        session.deleteActivePreset();
        save(session);
        assertShown("farming", "main");
    }

    @Test
    void deletingAnotherPresetDoesNotSwitch() {
        store.setIsland("garden");
        ButtonEditorSession session = openEditor();
        session.selectPreset("other");
        session.deleteActivePreset();
        assertEquals("farming", session.activePreset().id());
        save(session);
        assertShown("farming", "main");
    }

    @Test
    void deletingAnotherPresetKeepsTheNormalOne() {
        store.switchPreset("other");
        ButtonEditorSession session = openEditor();
        session.createPreset("New", List.of());
        session.deleteActivePreset();
        save(session);
        assertShown("other", "other");
    }

    @Test
    void pickingAPresetAfterDeletingTheOpenedOneSwitchesToIt() {
        ButtonEditorSession session = openEditor();
        session.deleteActivePreset();
        session.createPreset("New", List.of());
        String created = session.activePreset().id();
        save(session);
        assertShown(created, created);
    }

    @Test
    void changingIslandsWithTheEditorOpenDoesNotSwitch() {
        store.setIsland("hub");
        ButtonEditorSession session = openEditor();
        store.setIsland("garden");
        session.renameActivePreset("Renamed");
        save(session);
        assertShown("farming", "main");

        store.switchPreset("other");
        session = openEditor();
        store.setIsland("hub");
        session.renameActivePreset("Renamed too");
        save(session);
        assertShown("main", "main");
    }

    @Test
    void theEditorKnowsWhatIsShownElsewhere() {
        StoreData edited = store.dataToEdit();
        assertEquals("main", store.normalAfterSaving(edited, "main").id());
        assertEquals("other", store.normalAfterSaving(edited.withIsland("hub", "main"), "main").id());
        assertEquals("main", store.normalAfterSaving(edited.withActivePreset("farming"), "main").id());
        assertNull(store.normalAfterSaving(edited.withIsland("hub", "main").withIsland("rift", "other"), "main"));
    }

    @Test
    void buttonsAreOnlyShownOnTheirIslands() {
        ShortcutButton everywhere = ButtonStore.createStarterPreset().buttons().getFirst();
        ShortcutButton garden = everywhere.withId("garden").withIslands(new ShowOn(IslandScope.ONLY_ON, List.of("garden", "hub")));
        ShortcutButton notGarden = everywhere.withId("not").withIslands(new ShowOn(IslandScope.NOT_ON, List.of("garden")));
        store.setData(new StoreData(1, "p", List.of(new Preset("p", "P", List.of(), List.of(everywhere, garden, notGarden)))));

        assertEquals(List.of(everywhere, notGarden), store.visiblePreset().buttons());
        store.setIsland("garden");
        assertEquals(List.of(everywhere, garden), store.visiblePreset().buttons());
        assertSame(store.visiblePreset(), store.visiblePreset());
        store.setIsland("hub");
        assertEquals(List.of(everywhere, garden, notGarden), store.visiblePreset().buttons());

        String json = ButtonJson.GSON.toJson(store.getData(), StoreData.class);
        assertEquals(store.getData(), ButtonJson.GSON.fromJson(json, StoreData.class));
    }

    @Test
    void aFileCannotGiveAnIslandToTwoPresets() {
        StoreData shared = new StoreData(1, "a", List.of(
                new Preset("a", "A", List.of("hub", "garden"), List.of()),
                new Preset("b", "B", List.of("rift", "hub"), List.of())));
        StoreData read = ButtonJson.GSON.fromJson(ButtonJson.GSON.toJson(shared, StoreData.class), StoreData.class);
        assertEquals(List.of("hub", "garden"), read.findById("a").areas());
        assertEquals(List.of("rift"), read.findById("b").areas());
    }
}
