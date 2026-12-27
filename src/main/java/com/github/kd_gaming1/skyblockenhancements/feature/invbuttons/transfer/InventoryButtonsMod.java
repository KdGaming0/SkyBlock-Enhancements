package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ImportedIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonJson;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.StoreData;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonStore;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ButtonImportExport.ImportException;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ButtonImportExport.Problem;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ButtonImportExport.Result;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * The files of the mod Inventory Buttons, which are only read: its buttons in {@code invbuttons.json}, and
 * other sets that the player saved in {@code profiles}.
 */
public final class InventoryButtonsMod {

    public static final String MOD_ID = "inventorybuttons";
    static final String NAME = "Inventory Buttons";

    static final int MAX_NAME_LENGTH = ButtonModel.MAX_PRESET_NAME;
    private static final String CURRENT_FILE = "invbuttons.json";
    private static final String PROFILE_EXTENSION = ".json";

    /** One set of buttons. */
    public record Layout(String name, Path file) {

        /** What the mod shows now, instead of a saved profile. */
        public boolean isCurrent() {
            return file.getParent().endsWith(MOD_ID);
        }
    }

    /**
     * A layout with everything from the mod and the starter preset. {@code enabled} is whether the mod
     * showed any buttons.
     */
    public record Converted(StoreData data, boolean enabled, int presets, int buttons) {}

    private final Path folder;

    public InventoryButtonsMod(Path configFolder) {
        this.folder = configFolder.resolve(MOD_ID);
    }

    /** The current buttons first, if there are files of the mod. */
    public List<Layout> layouts() {
        List<Layout> layouts = new ArrayList<>();
        Path current = folder.resolve(CURRENT_FILE);
        if (Files.isRegularFile(current)) {
            layouts.add(new Layout(NAME, current));
        }
        Path profiles = folder.resolve("profiles");
        if (Files.isDirectory(profiles)) {
            try (Stream<Path> files = Files.list(profiles)) {
                files.filter(file -> Files.isRegularFile(file)
                                && file.getFileName().toString().endsWith(PROFILE_EXTENSION))
                        .map(file -> new Layout(profileName(file), file))
                        .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
                        .forEach(layouts::add);
            } catch (IOException | UncheckedIOException e) {
                SkyblockEnhancements.LOGGER.warn("Could not list the profiles in {}", profiles, e);
            }
        }
        return layouts;
    }

    private static String profileName(Path file) {
        String fileName = file.getFileName().toString();
        String name = fileName.substring(0, fileName.length() - PROFILE_EXTENSION.length()).strip();
        return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH).strip() : name;
    }

    /** The result has the name of the layout, since the file itself has none. */
    static Result read(Layout layout, ImportedIcons icons) throws ImportException {
        Result result = ButtonImportExport.parse(readText(layout.file()), icons);
        return new Result(
                result.source(), layout.name(), result.preset(), result.replacedIcons(), result.unknownItems());
    }

    private static String readText(Path file) throws ImportException {
        try {
            if (Files.size(file) > ButtonImportExport.MAX_LENGTH) {
                throw new ImportException(Problem.TOO_LARGE);
            }
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.warn("Could not read {}", file, e);
            throw new ImportException(Problem.UNREADABLE);
        }
    }

    /** Null if there are no buttons to convert. */
    public Converted convert(ImportedIcons icons) {
        Path currentFile = folder.resolve(CURRENT_FILE);
        Preset current = null;
        List<Preset> saved = new ArrayList<>();
        for (Layout layout : layouts()) {
            Preset preset = readPreset(layout, icons);
            if (preset == null) {
                continue;
            }
            if (layout.file().equals(currentFile)) {
                current = preset;
            } else if (current != null && hasSameButtons(current, preset)) {
                current = current.withName(preset.name()); // The profile that is loaded.
            } else {
                saved.add(preset);
            }
        }
        List<Preset> presets = new ArrayList<>();
        if (current != null) {
            presets.add(current);
        }
        presets.addAll(saved);
        if (presets.isEmpty()) {
            return null;
        }
        int buttons = presets.stream().mapToInt(preset -> preset.buttons().size()).sum();
        int converted = presets.size();
        presets.add(ButtonStore.createStarterPreset());
        StoreData data = new StoreData(ButtonModel.CURRENT_SCHEMA_VERSION, presets.getFirst().id(), presets);
        return new Converted(data, current != null && isTurnedOn(currentFile), converted, buttons);
    }

    private static Preset readPreset(Layout layout, ImportedIcons icons) {
        try {
            return read(layout, icons).preset().withName(layout.name());
        } catch (ImportException e) {
            if (e.problem() != Problem.NO_BUTTONS) {
                SkyblockEnhancements.LOGGER.warn(
                        "Could not convert the buttons in {}: {}",
                        layout.file(),
                        e.problem().name().toLowerCase(Locale.ROOT));
            }
            return null;
        }
    }

    private static boolean hasSameButtons(Preset a, Preset b) {
        return withoutIds(a).equals(withoutIds(b));
    }

    private static List<ShortcutButton> withoutIds(Preset preset) {
        return preset.buttons().stream().map(button -> button.withId("")).toList();
    }

    private static boolean isTurnedOn(Path file) {
        try {
            return !(JsonParser.parseString(readText(file)) instanceof JsonObject json)
                    || ButtonJson.getBoolean(json, "enabled", true);
        } catch (ImportException | JsonParseException e) {
            return true;
        }
    }
}
