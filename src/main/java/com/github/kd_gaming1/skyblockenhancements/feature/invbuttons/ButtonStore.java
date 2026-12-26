package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ShowIn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.StoreData;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.VanillaIcon;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Global JSON persistence for Inventory Buttons backed by {@link AtomicFiles}.
 * Shared across accounts and SkyBlock profiles so layouts also work in lobbies.
 */
public final class ButtonStore {

    public static final String FILE_NAME = "inventory_buttons.json";
    public static final String STARTER_PRESET_ID = "starter";

    private static final int READ_ATTEMPTS = 3;
    private static final long READ_RETRY_MILLIS = 100;

    private final Path file;
    private StoreData data;
    private long revision;
    /** The file is broken and could not be moved aside, so saving would destroy the only copy of the layout. */
    private boolean brokenFileInPlace;
    /** The file may be fine but could not be read, so it is left alone until the next load. */
    private boolean unreadable;

    public ButtonStore(Path file) {
        this.file = Objects.requireNonNull(file, "file");
        this.data = createDefaultStoreData();
        this.revision = 1L;
    }

    public StoreData getData() {
        return data;
    }

    public List<Preset> getPresets() {
        return data.presets();
    }

    public Preset getActivePreset() {
        return data.activePreset();
    }

    /** Whether changes are lost when the game closes, to keep a file that could not be read. */
    boolean isReadOnly() {
        return unreadable || brokenFileInPlace;
    }

    public long getRevision() {
        return revision;
    }

    /** Matches a preset by exact ID first, then case-insensitive display name. */
    public Preset findPreset(String idOrName) {
        return findPreset(data.presets(), idOrName);
    }

    static Preset findPreset(List<Preset> presets, String idOrName) {
        if (idOrName == null || idOrName.isBlank()) {
            return null;
        }
        String query = idOrName.trim();
        for (Preset preset : presets) {
            if (preset.id().equals(query)) {
                return preset;
            }
        }
        for (Preset preset : presets) {
            if (preset.name().equalsIgnoreCase(query) || preset.id().equalsIgnoreCase(query)) {
                return preset;
            }
        }
        return null;
    }

    /** Switches the active preset and persists the selection. Returns the matched preset, or {@code null}. */
    public Preset switchPreset(String idOrName) {
        Preset target = findPreset(idOrName);
        if (target == null) {
            return null;
        }
        if (!Objects.equals(data.activePresetId(), target.id())) {
            this.data = data.withActivePreset(target.id());
            this.revision++;
            saveAsync();
        }
        return target;
    }

    /**
     * Loads from disk, initializing the starter preset if missing or quarantining corrupt JSON. A file
     * that cannot be read is kept, and nothing is saved over it.
     */
    public void load() {
        unreadable = false;
        if (Files.notExists(file)) {
            setData(createDefaultStoreData());
            return;
        }
        try {
            String raw = readFile();
            StoreData parsed = ButtonJson.GSON.fromJson(raw, StoreData.class);
            if (parsed == null || parsed.presets().isEmpty()) {
                SkyblockEnhancements.LOGGER.warn(
                        "Inventory buttons file {} was empty or had no presets; resetting to starter layout", file);
                replaceBrokenFile();
                return;
            }
            this.data = parsed;
            this.revision++;
            this.brokenFileInPlace = false;
        } catch (CharacterCodingException | JsonParseException e) {
            SkyblockEnhancements.LOGGER.error(
                    "Failed to load inventory buttons from {}; quarantining and resetting to starter layout", file, e);
            replaceBrokenFile();
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.error(
                    "Could not read inventory buttons from {}; using the starter layout without saving", file, e);
            this.unreadable = true;
            setData(createDefaultStoreData());
        }
    }

    /** Tries a few times, since another program can lock the file for a moment. */
    private String readFile() throws IOException {
        for (int attempt = 1; ; attempt++) {
            try {
                return Files.readString(file, StandardCharsets.UTF_8);
            } catch (CharacterCodingException e) {
                throw e; // Not text, which waiting does not change.
            } catch (IOException e) {
                if (attempt == READ_ATTEMPTS) {
                    throw e;
                }
            }
            try {
                Thread.sleep(READ_RETRY_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while waiting to read " + file, e);
            }
        }
    }

    private void replaceBrokenFile() {
        this.brokenFileInPlace = true;
        setData(createDefaultStoreData());
    }

    /** Tries again to move a broken file aside. False while the file must not be overwritten. */
    private boolean canWrite() {
        if (unreadable) {
            return false;
        }
        if (brokenFileInPlace) {
            brokenFileInPlace = !AtomicFiles.quarantine(file);
        }
        return !brokenFileInPlace;
    }

    public void setData(StoreData newData) {
        this.data = Objects.requireNonNull(newData, "newData");
        this.revision++;
        saveAsync();
    }

    private void saveAsync() {
        if (!canWrite()) {
            SkyblockEnhancements.LOGGER.error("Not saving inventory buttons, to keep the existing file {}", file);
            return;
        }
        String json = ButtonJson.GSON.toJson(data, StoreData.class);
        AtomicFiles.writeStringAsync(file, json);
    }

    public static StoreData createDefaultStoreData() {
        Preset starter = createStarterPreset();
        return new StoreData(ButtonModel.CURRENT_SCHEMA_VERSION, starter.id(), false, List.of(starter));
    }

    public static Preset createStarterPreset() {
        List<ShortcutButton> buttons = List.of(
                starterButton("starter_hub", "Hub", "/warp hub", "minecraft:compass", 0),
                starterButton("starter_island", "Private Island", "/warp home", "minecraft:oak_sapling", 1),
                starterButton("starter_ec", "Ender Chest", "/ec", "minecraft:ender_chest", 2),
                starterButton("starter_storage", "Storage", "/storage", "minecraft:chest", 3),
                starterButton("starter_wardrobe", "Wardrobe", "/wd", "minecraft:leather_chestplate", 4),
                starterButton("starter_pets", "Pets", "/pets", "minecraft:bone", 5));
        return new Preset(STARTER_PRESET_ID, "SkyBlock Starter", List.of(), buttons);
    }

    private static ShortcutButton starterButton(
            String id, String label, String command, String itemId, int order) {
        return new ShortcutButton(
                id,
                label,
                new Docked(DockEdge.TOP, 0, order, 0, 0),
                ButtonModel.DEFAULT_BUTTON_SIZE,
                new VanillaIcon(itemId),
                ButtonStyle.VANILLA,
                ShowIn.EVERYWHERE,
                Map.of(ClickTrigger.LEFT, new RunCommand(command)));
    }
}
