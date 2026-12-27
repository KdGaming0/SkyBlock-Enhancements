package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowIn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.StoreData;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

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
    /** Called on the writer thread. */
    private final Runnable onSaveFailed;
    private StoreData data;
    private long revision;
    /** The key of the SkyBlock island the player is on, or null. */
    private String island;
    /**
     * Shown instead of the normal preset, or null. This is the preset of the current island, or one the
     * player switched to by hand, and lasts until the player changes islands. It is never saved.
     */
    private String islandPresetId;
    /** The shown preset without the buttons for other islands, kept until the revision changes. */
    private Preset visiblePreset;
    private long visibleRevision;
    /** The file is broken and could not be moved aside, so saving would destroy the only copy of the layout. */
    private boolean brokenFileInPlace;
    /** The file may be fine but could not be read, so it is left alone until the next load. */
    private boolean unreadable;

    public ButtonStore(Path file) {
        this(file, () -> {});
    }

    public ButtonStore(Path file, Runnable onSaveFailed) {
        this.file = Objects.requireNonNull(file, "file");
        this.onSaveFailed = Objects.requireNonNull(onSaveFailed, "onSaveFailed");
        this.data = createDefaultStoreData();
        this.revision = 1L;
    }

    public StoreData getData() {
        return data;
    }

    public List<Preset> getPresets() {
        return data.presets();
    }

    /** The preset for where the player is, or null if every preset is only for other islands. */
    public Preset getActivePreset() {
        Preset islandPreset = islandPresetId != null ? data.findById(islandPresetId) : null;
        return islandPreset != null ? islandPreset : data.normalPreset();
    }

    /** {@link #getActivePreset()} with only the buttons that are shown on the current island. */
    public Preset visiblePreset() {
        if (visibleRevision != revision) {
            visibleRevision = revision;
            Preset active = getActivePreset();
            if (active == null) {
                visiblePreset = null;
            } else {
                List<ShortcutButton> buttons = active.buttons();
                int size = buttons.size();
                List<ShortcutButton> filtered = null;
                for (int i = 0; i < size; i++) {
                    ShortcutButton button = buttons.get(i);
                    if (!button.islands().includes(island)) {
                        if (filtered == null) {
                            filtered = new ArrayList<>(size - 1);
                            for (int j = 0; j < i; j++) {
                                filtered.add(buttons.get(j));
                            }
                        }
                    } else if (filtered != null) {
                        filtered.add(button);
                    }
                }
                visiblePreset = filtered == null ? active : active.withButtons(filtered);
            }
        }
        return visiblePreset;
    }

    /** The key of the new SkyBlock island, or null when not on SkyBlock. */
    public void setIsland(String newIsland) {
        if (!Objects.equals(newIsland, island)) {
            island = newIsland;
            showOnIsland(data.presetFor(newIsland));
        }
    }

    private void showOnIsland(Preset preset) {
        islandPresetId = preset != null ? preset.id() : null;
        revision++;
    }

    /** Whether changes are lost when the game closes, to keep a file that could not be read. */
    public boolean isReadOnly() {
        return unreadable || brokenFileInPlace;
    }

    public long getRevision() {
        return revision;
    }

    /** Matches a preset by exact ID first, then case-insensitive display name. */
    public Preset findPreset(String idOrName) {
        return findPreset(data.presets(), idOrName);
    }

    public static Preset findPreset(List<Preset> presets, String idOrName) {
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

    /**
     * Switches the preset, and returns it or {@code null} if there is none. This is saved, unless that
     * preset or the current island has to do with switching by island. It then lasts until the next island.
     */
    public Preset switchPreset(String idOrName) {
        Preset target = findPreset(idOrName);
        if (target == null) {
            return null;
        }
        if (target == getActivePreset()) {
            return target;
        }
        if (canBeNormal(data, target)) {
            showOnIsland(null);
            setData(data.withActivePreset(target.id()));
        } else {
            showOnIsland(target);
        }
        return target;
    }

    /**
     * Loads from disk, initializing the starter preset if missing or quarantining corrupt JSON. A file
     * that cannot be read is kept, and nothing is saved over it.
     */
    public void load() {
        load(ButtonStore::createDefaultStoreData);
    }

    /** {@code firstLayout} is only asked for if nothing was ever saved. */
    public void load(Supplier<StoreData> firstLayout) {
        unreadable = false;
        if (Files.notExists(file)) {
            setData(firstLayout.get());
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

    /** Whether switching to this preset here changes the normal one. */
    private boolean canBeNormal(StoreData layout, Preset preset) {
        return preset.areas().isEmpty() && layout.presetFor(island) == null;
    }

    /** The layout for the editor, which starts with the preset that is shown now. */
    public StoreData dataToEdit() {
        Preset active = getActivePreset();
        return active != null ? data.withActivePreset(active.id()) : data;
    }

    /**
     * The preset the editor opened with, or the first one if that was deleted. Deleting a preset leads
     * back to it, so only another one that is open was picked by the player.
     */
    public static Preset startingPreset(StoreData edited, String openedPresetId) {
        Preset opened = edited.findById(openedPresetId);
        return opened != null ? opened : edited.presets().getFirst();
    }

    /**
     * Opening another preset in the editor counts as switching by hand. This does not look at what is
     * shown now, since the island can change while the editor is open.
     */
    private static boolean switchedPreset(StoreData edited, String openedPresetId) {
        return edited.activePreset() != startingPreset(edited, openedPresetId);
    }

    /** What the normal preset would be after {@link #saveEdited}, or null if there would be none. */
    public Preset normalAfterSaving(StoreData edited, String openedPresetId) {
        Preset open = edited.activePreset();
        if (switchedPreset(edited, openedPresetId) && canBeNormal(edited, open)) {
            return open;
        }
        Preset before = data.normalPreset();
        Preset kept = before != null ? edited.findById(before.id()) : null;
        return kept != null && kept.areas().isEmpty() ? kept : edited.normalPreset();
    }

    /** Saves a layout from the editor, which was opened with the preset {@code openedPresetId}. */
    public void saveEdited(StoreData edited, String openedPresetId) {
        Preset open = edited.activePreset();
        Preset normal = normalAfterSaving(edited, openedPresetId);
        Preset forIsland = edited.presetFor(island);
        if (switchedPreset(edited, openedPresetId) && (forIsland != null || canBeNormal(edited, open))) {
            showOnIsland(forIsland != null ? open : null);
        } else if (!keepsSwitchByHand(edited, forIsland)) {
            showOnIsland(forIsland);
        }
        setData(normal != null ? edited.withActivePreset(normal.id()) : edited);
    }

    /** Whether a preset switched to by hand still exists, and the island was not given to another one. */
    private boolean keepsSwitchByHand(StoreData edited, Preset forIsland) {
        Preset before = data.presetFor(island);
        String idBefore = before != null ? before.id() : null;
        return islandPresetId != null
                && !islandPresetId.equals(idBefore)
                && edited.findById(islandPresetId) != null
                && (forIsland == null || forIsland.id().equals(idBefore));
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
        AtomicFiles.writeStringAsync(file, json, e -> {
            SkyblockEnhancements.LOGGER.error("Could not save inventory buttons to {}", file, e);
            onSaveFailed.run();
        });
    }

    public static StoreData createDefaultStoreData() {
        Preset starter = createStarterPreset();
        return new StoreData(ButtonModel.CURRENT_SCHEMA_VERSION, starter.id(), List.of(starter));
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
