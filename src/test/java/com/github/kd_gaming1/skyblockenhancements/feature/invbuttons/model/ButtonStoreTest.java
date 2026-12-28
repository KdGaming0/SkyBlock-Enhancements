package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchor;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CopyText;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CustomImageIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IconSpec;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MenuTitle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MissingIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.OpenScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.OpenUrl;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Placement;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ScreenScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowIn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkullIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.StoreData;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SwitchPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ToggleSetting;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.UnknownAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.UnknownIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker.RecentMenus;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.JsonFile;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ButtonStoreTest {

    @TempDir
    Path tempDir;

    /** Saves run in the background, and one still running would make the temp folder cleanup fail. */
    @AfterEach
    void finishWrites() {
        AtomicFiles.awaitWrites();
    }

    @Test
    void missingFileCreatesStarterPresetAndPersists() {
        Path file = tempDir.resolve("inventory_buttons.json");
        ButtonStore store = new ButtonStore(file);
        store.load();
        AtomicFiles.awaitWrites();

        assertTrue(Files.exists(file));
        Preset active = store.getActivePreset();
        assertNotNull(active);
        assertEquals(ButtonStore.STARTER_PRESET_ID, active.id());
        assertFalse(active.buttons().isEmpty());

        ButtonStore reloaded = new ButtonStore(file);
        reloaded.load();
        assertEquals(store.getData(), reloaded.getData());
    }

    @Test
    void savesTheNamesOfMissingIcons() {
        IconSpec icon = new MissingIcon("BEE;4");
        assertEquals(icon, ButtonJson.GSON.fromJson(ButtonJson.GSON.toJson(icon, IconSpec.class), IconSpec.class));
    }

    @Test
    void saveLoadRoundTripPreservesAllFields() throws IOException {
        Path file = tempDir.resolve("inventory_buttons.json");

        ShortcutButton b1 = new ShortcutButton(
                "btn_hub",
                "Hub",
                new Anchored(Anchor.TOP_RIGHT, -22, -24),
                22,
                new VanillaIcon("minecraft:compass", true, 0x33AAFF),
                ButtonStyle.FLAT_DARK,
                new ShowIn(
                        ScreenScope.ONLY_IN,
                        List.of(
                                MenuTitle.containing("SkyBlock Menu"),
                                MenuTitle.exactly("Pets"),
                                MenuTitle.matching("^Bazaar"))),
                Map.of(
                        ClickTrigger.LEFT, new RunCommand("/warp hub"),
                        ClickTrigger.RIGHT, new CopyText("https://sky.shiiyu.moe/stats/{player}"),
                        ClickTrigger.SHIFT_LEFT, new OpenUrl("https://wiki.hypixel.net"),
                        ClickTrigger.SHIFT_RIGHT, new SwitchPreset("dungeons"),
                        ClickTrigger.MIDDLE, new ToggleSetting("enableFullbright")));

        ShortcutButton b2 = new ShortcutButton(
                "btn_sb",
                "Hyperion",
                new Docked(DockEdge.LEFT, 1, 2, -4, 6),
                20,
                new SkyblockIcon("HYPERION", "minecraft:iron_sword", "hypixel_skyblock:hyperion", 7.5f, null, null, true),
                ButtonStyle.TRANSPARENT,
                ShowIn.EVERYWHERE,
                Map.of(ClickTrigger.LEFT, new OpenScreen("editor")));

        ShortcutButton b3 = new ShortcutButton(
                "btn_skull",
                "Custom Skull",
                new Anchored(Anchor.BOTTOM_LEFT, 0, 4),
                18,
                new SkullIcon("eyJ0ZXh0dXJlcyI6e319"),
                ButtonStyle.SLOT,
                ShowIn.EVERYWHERE,
                Map.of());

        ShortcutButton b4 = new ShortcutButton(
                "btn_png",
                "Custom PNG",
                new Anchored(Anchor.BOTTOM_RIGHT, 4, 4),
                24,
                new CustomImageIcon("warp.png"),
                ButtonStyle.TRANSPARENT,
                ShowIn.EVERYWHERE,
                Map.of());

        Preset main = new Preset("main", "Main", List.of("Hub", "Private Island"), List.of(b1, b2));
        Preset dungeons = new Preset("dungeons", "Dungeons", List.of("Dungeon"), List.of(b3, b4));
        StoreData original = new StoreData(ButtonModel.CURRENT_SCHEMA_VERSION, "dungeons", List.of(main, dungeons));

        ButtonStore writer = new ButtonStore(file);
        writer.setData(original);
        AtomicFiles.awaitWrites();

        ButtonStore reader = new ButtonStore(file);
        reader.load();

        assertEquals(original, reader.getData());
        assertEquals("dungeons", reader.getData().activePresetId());
    }

    @Test
    void aPickedCornerIsSaved() {
        for (boolean picked : new boolean[] {true, false}) {
            Placement placement = new Anchored(Anchor.BOTTOM_LEFT, 3, -4, picked);
            String json = ButtonJson.GSON.toJson(placement, Placement.class);
            assertEquals(placement, ButtonJson.GSON.fromJson(json, Placement.class));
        }
    }

    @Test
    void defaultLookIsSavedAndTakenFromTheButtonsWhenMissing() {
        ShortcutButton big = new ShortcutButton(
                "b", "", null, 26, null, ButtonStyle.SLOT, null, Map.of(), 0xABCDEF);
        Preset saved = new Preset("p", "P", List.of(), List.of(big), ButtonStyle.TRANSPARENT, 18, 0x123456, null, null);
        String json = ButtonJson.GSON.toJson(saved, Preset.class);
        assertEquals(saved, ButtonJson.GSON.fromJson(json, Preset.class));

        // Layouts saved before presets had a default look.
        JsonObject old = ButtonJson.GSON.fromJson(json, JsonObject.class);
        old.remove("defaultStyle");
        old.remove("defaultSize");
        old.remove("defaultColor");
        Preset loaded = ButtonJson.GSON.fromJson(old, Preset.class);
        assertEquals(ButtonStyle.SLOT, loaded.defaultStyle());
        assertEquals(26, loaded.defaultSize());
        assertEquals(ButtonModel.DEFAULT_BUTTON_COLOR, loaded.defaultColor());
    }

    @Test
    void unknownActionAndIconTypesArePreservedVerbatimOnRoundTrip() throws IOException {
        Path file = tempDir.resolve("future_v22.json");
        String futureJson = """
                {
                  "schemaVersion": 2,
                  "activePresetId": "default",
                  "autoSwitchPresets": false,
                  "presets": [
                    {
                      "id": "default",
                      "name": "Future Layout",
                      "buttons": [
                        {
                          "id": "folder_warps",
                          "label": "Warps Folder",
                          "placement": { "type": "anchored", "anchor": "TOP_LEFT", "offsetX": 0, "offsetY": -24 },
                          "size": 20,
                          "icon": { "type": "animated_sprite", "sheet": "warps.png", "fps": 12 },
                          "style": "VANILLA",
                          "scope": "ALL_CONTAINERS",
                          "actions": {
                            "LEFT": {
                              "type": "open_folder",
                              "folderId": "warps",
                              "columns": 3,
                              "children": ["hub", "garden"]
                            }
                          }
                        },
                        {
                          "id": "mixed_btn",
                          "label": "Mixed",
                          "placement": { "type": "anchored", "anchor": "TOP_LEFT", "offsetX": 22, "offsetY": -24 },
                          "size": 20,
                          "icon": { "type": "vanilla", "itemId": "minecraft:compass" },
                          "style": "VANILLA",
                          "scope": "ALL_CONTAINERS",
                          "actions": {
                            "LEFT": { "type": "run_command", "command": "/warp hub" },
                            "RIGHT": { "type": "open_folder", "folderId": "quick" }
                          }
                        }
                      ]
                    }
                  ]
                }
                """;
        Files.writeString(file, futureJson, StandardCharsets.UTF_8);

        ButtonStore store = new ButtonStore(file);
        store.load();

        assertEquals(2, store.getData().schemaVersion());
        List<ShortcutButton> buttons = store.getActivePreset().buttons();
        assertEquals(2, buttons.size());

        ShortcutButton folderBtn = buttons.get(0);
        assertTrue(folderBtn.isDisabledUnknown());
        UnknownIcon unknownIcon = assertInstanceOf(UnknownIcon.class, folderBtn.icon());
        assertEquals("animated_sprite", unknownIcon.type());

        ButtonAction leftAction = folderBtn.actionFor(ClickTrigger.LEFT);
        UnknownAction unknownAction = assertInstanceOf(UnknownAction.class, leftAction);
        assertEquals("open_folder", unknownAction.type());
        assertFalse(unknownAction.isSupported());

        ShortcutButton mixedBtn = buttons.get(1);
        assertFalse(mixedBtn.isDisabledUnknown());
        assertInstanceOf(RunCommand.class, mixedBtn.actionFor(ClickTrigger.LEFT));
        assertInstanceOf(UnknownAction.class, mixedBtn.actionFor(ClickTrigger.RIGHT));

        // Re-save and verify every unknown JSON field survived verbatim.
        store.setData(store.getData());
        AtomicFiles.awaitWrites();
        JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject savedFolderBtn = root.getAsJsonArray("presets")
                .get(0).getAsJsonObject()
                .getAsJsonArray("buttons")
                .get(0).getAsJsonObject();

        JsonObject savedIcon = savedFolderBtn.getAsJsonObject("icon");
        assertEquals("animated_sprite", savedIcon.get("type").getAsString());
        assertEquals("warps.png", savedIcon.get("sheet").getAsString());
        assertEquals(12, savedIcon.get("fps").getAsInt());

        JsonObject savedAction = savedFolderBtn.getAsJsonObject("actions").getAsJsonObject("LEFT");
        assertEquals("open_folder", savedAction.get("type").getAsString());
        assertEquals("warps", savedAction.get("folderId").getAsString());
        assertEquals(3, savedAction.get("columns").getAsInt());
        JsonArray children = savedAction.getAsJsonArray("children");
        assertEquals(2, children.size());
        assertEquals("hub", children.get(0).getAsString());
        assertEquals("garden", children.get(1).getAsString());
    }

    @Test
    void corruptFileIsQuarantinedAndResetToStarter() throws IOException {
        Path file = tempDir.resolve("inventory_buttons.json");
        Files.writeString(file, "{ definitely not valid json", StandardCharsets.UTF_8);

        ButtonStore store = new ButtonStore(file);
        store.load();
        AtomicFiles.awaitWrites();

        assertTrue(Files.exists(tempDir.resolve("inventory_buttons.json.corrupt")));
        assertTrue(Files.exists(file));
        assertEquals(ButtonStore.STARTER_PRESET_ID, store.getActivePreset().id());
    }

    @Test
    void fileThatIsNotTextIsQuarantined() throws IOException {
        Path file = tempDir.resolve("inventory_buttons.json");
        byte[] notText = {(byte) 0xFF, (byte) 0xFE, 0};
        Files.write(file, notText);

        new ButtonStore(file).load();
        AtomicFiles.awaitWrites();

        assertArrayEquals(notText, Files.readAllBytes(tempDir.resolve("inventory_buttons.json.corrupt")));
        assertTrue(Files.readString(file).contains(ButtonStore.STARTER_PRESET_ID));
    }

    @Test
    void saysWhenSavingFails() throws IOException {
        Path folder = tempDir.resolve("config");
        Files.writeString(folder, "A file where the folder should be");
        AtomicInteger failures = new AtomicInteger();

        ButtonStore store = new ButtonStore(folder.resolve("inventory_buttons.json"), failures::incrementAndGet);
        store.setData(ButtonStore.createDefaultStoreData());
        AtomicFiles.awaitWrites();

        assertEquals(1, failures.get());
    }

    @Test
    void unreadableFileIsLeftAloneUntilItLoads() throws IOException {
        Path file = tempDir.resolve("inventory_buttons.json");
        Files.createDirectory(file); // Exists, but reading it fails.

        ButtonStore store = new ButtonStore(file);
        store.load();
        assertTrue(store.isReadOnly());
        store.setData(ButtonStore.createDefaultStoreData());
        AtomicFiles.awaitWrites();
        assertEquals(ButtonStore.STARTER_PRESET_ID, store.getActivePreset().id());
        assertTrue(Files.isDirectory(file));
        assertFalse(Files.exists(tempDir.resolve("inventory_buttons.json.corrupt")));

        Files.delete(file);
        store.load();
        AtomicFiles.awaitWrites();
        assertTrue(Files.isRegularFile(file));
        assertFalse(store.isReadOnly());
    }

    @Test
    void brokenFileIsNeverOverwrittenWhileItCannotBeMovedAside() throws IOException {
        for (String broken : List.of("{ definitely not valid json", "{\"presets\": []}")) {
            Path file = tempDir.resolve("inventory_buttons.json");
            Files.writeString(file, broken, StandardCharsets.UTF_8);
            Path backup = tempDir.resolve("inventory_buttons.json.corrupt");
            Path blocker = backup.resolve("blocker"); // A folder with something in it cannot be replaced.
            Files.deleteIfExists(backup);
            Files.createDirectories(blocker);

            ButtonStore store = new ButtonStore(file);
            store.load();
            store.setData(ButtonStore.createDefaultStoreData());
            AtomicFiles.awaitWrites();
            assertEquals(ButtonStore.STARTER_PRESET_ID, store.getActivePreset().id());
            assertEquals(broken, Files.readString(file));

            Files.delete(blocker);
            store.setData(ButtonStore.createDefaultStoreData());
            AtomicFiles.awaitWrites();
            assertEquals(broken, Files.readString(backup));
            assertTrue(Files.readString(file).contains(ButtonStore.STARTER_PRESET_ID));
        }
    }

    @Test
    void switchPresetMatchesByIdOrCaseInsensitiveNameAndPersists() throws IOException {
        Path file = tempDir.resolve("presets.json");
        Preset starter = ButtonStore.createStarterPreset();
        Preset dungeons = new Preset("dungeons", "Dungeon Runs", List.of(), List.of());
        StoreData initial = new StoreData(
                ButtonModel.CURRENT_SCHEMA_VERSION, starter.id(), List.of(starter, dungeons));

        ButtonStore store = new ButtonStore(file);
        store.setData(initial);

        assertNull(store.switchPreset("nonexistent"));
        assertEquals("starter", store.getActivePreset().id());

        Preset byName = store.switchPreset("dungeon runs");
        assertNotNull(byName);
        assertEquals("dungeons", byName.id());
        AtomicFiles.awaitWrites();

        ButtonStore reloaded = new ButtonStore(file);
        reloaded.load();
        assertEquals("dungeons", reloaded.getActivePreset().id());

        Preset byId = reloaded.switchPreset("starter");
        assertNotNull(byId);
        assertEquals("starter", reloaded.getActivePreset().id());
    }

    @Test
    void repeatedAndMissingIdsBecomeUnique() {
        String json = """
                {"activePresetId": "main", "presets": [
                  {"id": "main", "name": "First", "buttons": [
                    {"id": "hub", "label": "A"}, {"id": "hub", "label": "B"}, {"label": "C"}, {"label": "D"}]},
                  {"id": "main", "name": "Second", "buttons": [{"id": "hub", "label": "E"}]}]}
                """;
        StoreData data = ButtonJson.GSON.fromJson(json, StoreData.class);

        assertEquals("First", data.activePreset().name());
        assertEquals("hub", data.activePreset().buttons().getFirst().id());
        assertEquals(4, data.activePreset().buttons().stream().map(ShortcutButton::id).distinct().count());
        assertEquals(2, data.presets().stream().map(Preset::id).distinct().count());
        assertEquals("hub", data.presets().getLast().buttons().getFirst().id()); // Only unique within a preset.
    }

    @Test
    void defaultMenusAreSavedAndTakenFromTheButtonsWhenMissing() {
        ShowIn storage = new ShowIn(ScreenScope.NOT_IN, List.of(MenuTitle.containing("Ender Chest")));
        ShowIn bazaar = new ShowIn(ScreenScope.ONLY_IN, List.of(MenuTitle.matching("^Bazaar")));
        String saved = "{\"id\":\"p\",\"showIn\":{\"scope\":\"ONLY_IN\",\"menus\":[{\"title\":\"Chest\"}]}}";
        assertEquals(
                List.of(MenuTitle.containing("Chest")),
                ButtonJson.GSON.fromJson(saved, Preset.class).showIn().menus());
        Preset preset = new Preset("p", "P", List.of(), List.of()).withDefaultShowIn(storage).withShowIn(bazaar);
        String json = ButtonJson.GSON.toJson(preset, Preset.class);
        assertEquals(storage, ButtonJson.GSON.fromJson(json, Preset.class).defaultShowIn());
        assertEquals(bazaar, ButtonJson.GSON.fromJson(json, Preset.class).showIn());

        String old = """
                {"id": "p", "buttons": [{"id": "a", "scope": "PLAYER_INVENTORY_ONLY"}]}
                """;
        assertEquals(
                ScreenScope.PLAYER_INVENTORY_ONLY,
                ButtonJson.GSON.fromJson(old, Preset.class).defaultShowIn().scope());
        // Taking this from the buttons would hide any that are changed later.
        assertEquals(ShowIn.EVERYWHERE, ButtonJson.GSON.fromJson(old, Preset.class).showIn());
    }

    @Test
    void recentMenusKeepTheNewestAndCountPagesAsOne() {
        RecentMenus menus = new RecentMenus();
        assertTrue(menus.add("Ender Chest (1/9)"));
        assertTrue(menus.add("Bazaar"));
        assertFalse(menus.add("Ender Chest (2/9)"));
        assertEquals(List.of("Ender Chest (2/9)", "Bazaar"), menus.newestFirst());

        for (int i = 0; i < 2 * RecentMenus.MAX; i++) {
            menus.add("Menu " + i);
        }
        assertEquals(RecentMenus.MAX, menus.newestFirst().size());
        assertEquals("Menu " + (2 * RecentMenus.MAX - 1), menus.newestFirst().getFirst());
    }

    private static RecentMenus loadRecentMenus(Path file) {
        return RecentMenus.load(new JsonFile<>(file, AtomicFiles.prettyGson(), String[].class));
    }

    @Test
    void recentMenusSurviveARestartAndADamagedFile() throws IOException {
        Path file = tempDir.resolve(RecentMenus.FILE_NAME);
        RecentMenus menus = new RecentMenus();
        menus.add("Bazaar");
        menus.add("Auction House");
        Files.writeString(file, menus.toJson());
        assertEquals(List.of("Auction House", "Bazaar"), loadRecentMenus(file).newestFirst());

        Files.writeString(file, "{broken");
        assertTrue(loadRecentMenus(file).newestFirst().isEmpty());
        assertEquals("{broken", Files.readString(tempDir.resolve(RecentMenus.FILE_NAME + ".corrupt")));
    }

    @Test
    void withoutPageMatchesReferenceRegexAcrossEdgeCases() {
        java.util.regex.Pattern ref = java.util.regex.Pattern.compile("\\s*\\(\\d+/\\d+\\)\\s*");
        String[] samples = {
            "",
            "   ",
            "Bazaar",
            "  Bazaar  ",
            "Ender Chest (1/9)",
            "(3/7) Hunting Box",
            "Storage (2/5) Page",
            "A   (1/2)   (3/4)   B",
            "(1/2)",
            "   (10/20)   ",
            "Item (not/num) (2/3)",
            "Item (50/abc)",
            "Item () (/) (1/) (/2)",
            "Tab\t(1/2)\tEnd",
            "NoClose (1/2",
            "Nested ((1/2)) End"
        };
        for (String sample : samples) {
            assertEquals(ref.matcher(sample).replaceAll(" ").trim(), MenuTitle.withoutPage(sample), "sample=" + sample);
        }
    }

    @Test
    void menuTitleRegexAndPlainMatchingStayExactWhenCached() {
        MenuTitle plain = MenuTitle.containing("Storage Page");
        assertTrue(plain.matches("Storage (2/5) Page"));
        assertTrue(plain.matches("storage page"));
        assertFalse(plain.matches("Bazaar"));

        MenuTitle regex = MenuTitle.matching("^Ender.*\\(\\d+/\\d+\\)$");
        assertTrue(regex.isValid());
        assertTrue(regex.matches("Ender Chest (2/9)"));
        assertFalse(regex.matches("Bazaar (2/9)"));

        MenuTitle broken = MenuTitle.matching("[unclosed");
        assertFalse(broken.isValid());
        assertFalse(broken.matches("[unclosed"));
    }
}
