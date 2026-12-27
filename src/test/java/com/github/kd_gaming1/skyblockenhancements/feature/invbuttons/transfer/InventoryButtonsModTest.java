package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ImportedIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonStore;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.InventoryButtonsMod.Converted;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Converting the files of the mod Inventory Buttons on the first start. */
class InventoryButtonsModTest {

    private static final String HUB = "[{\"x\":0,\"y\":-20,\"command\":\"/hub\",\"itemId\":\"minecraft:chest\"}]";
    private static final String TWO = "[{\"x\":0,\"y\":-20,\"command\":\"/pets\",\"itemId\":\"minecraft:bone\"},"
            + "{\"x\":20,\"y\":-20,\"command\":\"/ec\",\"itemId\":\"minecraft:ender_chest\"}]";
    private static final ImportedIcons ICONS = new ImportedIcons(_ -> true, _ -> null);

    @TempDir
    Path config;

    @AfterEach
    void finishWrites() {
        AtomicFiles.awaitWrites();
    }

    private void current(boolean enabled, String buttons) throws IOException {
        write("invbuttons.json", "{\"enabled\":" + enabled + ",\"showTooltips\":true,\"buttons\":" + buttons + "}");
    }

    private void write(String name, String content) throws IOException {
        Path file = config.resolve("inventorybuttons").resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private Converted convert() {
        return new InventoryButtonsMod(config).convert(ICONS);
    }

    private static List<String> names(Converted converted) {
        return converted.data().presets().stream().map(Preset::name).toList();
    }

    @Test
    void nothingToConvertWithoutButtons() throws IOException {
        assertNull(convert());
        current(true, "[]"); // The mod saves this when it was never used.
        assertNull(convert());
    }

    @Test
    void convertsCurrentButtonsAndProfiles() throws IOException {
        current(true, HUB);
        write("profiles/Dungeons.json", TWO);
        write("profiles/broken.json", "[{");
        write("profiles/notes.txt", HUB);

        Converted converted = convert();

        assertTrue(converted.enabled());
        assertEquals(2, converted.presets());
        assertEquals(3, converted.buttons());
        assertEquals(List.of("Inventory Buttons", "Dungeons", "SkyBlock Starter"), names(converted));
        assertEquals("Inventory Buttons", converted.data().activePreset().name());
        assertEquals(3, converted.data().presets().stream().map(Preset::id).distinct().count());
    }

    @Test
    void onlyTheFileOutsideTheProfilesIsCurrent() throws IOException {
        current(true, HUB);
        write("profiles/invbuttons.json", TWO);

        assertEquals(
                List.of(true, false),
                new InventoryButtonsMod(config).layouts().stream().map(InventoryButtonsMod.Layout::isCurrent).toList());
    }

    @Test
    void layoutsAreReadWithTheirName() throws Exception {
        current(true, HUB);
        write("profiles/Dungeons.json", TWO);

        List<String> names = new ArrayList<>();
        for (InventoryButtonsMod.Layout layout : new InventoryButtonsMod(config).layouts()) {
            names.add(InventoryButtonsMod.read(layout, ICONS).name());
        }
        assertEquals(List.of("Inventory Buttons", "Dungeons"), names);
    }

    @Test
    void loadedProfileIsNotAddedTwice() throws IOException {
        current(true, HUB);
        write("profiles/Main.json", HUB);

        assertEquals(List.of("Main", "SkyBlock Starter"), names(convert()));
    }

    @Test
    void staysOffIfNoButtonsWereShown() throws IOException {
        current(false, HUB);
        assertFalse(convert().enabled());

        current(true, "[]");
        write("profiles/Main.json", HUB);
        assertFalse(convert().enabled());
        assertEquals("Main", convert().data().activePreset().name());
    }

    @Test
    void brokenFilesAreLeftAlone() throws IOException {
        write("invbuttons.json", "{\"buttons\": [");

        assertNull(convert());
        assertEquals("{\"buttons\": [", Files.readString(config.resolve("inventorybuttons/invbuttons.json")));
    }

    @Test
    void convertsOnlyOnTheFirstStart() throws IOException {
        current(true, HUB);
        Path file = config.resolve(ButtonStore.FILE_NAME);
        ButtonStore first = new ButtonStore(file);
        first.load(() -> convert().data());
        AtomicFiles.awaitWrites();

        ButtonStore second = new ButtonStore(file);
        second.load(() -> fail("There is a saved layout"));

        assertEquals("Inventory Buttons", second.getActivePreset().name());
        assertEquals(first.getData(), second.getData());
    }
}
