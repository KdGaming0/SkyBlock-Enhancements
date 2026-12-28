package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Base class for JSON data persisted per SkyBlock profile directory.
 *
 * <p>Subclasses implement {@link #readFrom(JsonObject, int)}, {@link #writeTo(JsonObject)}, and
 * {@link #clearMemory()}, and call {@link #markDirty()} whenever in-memory state mutates. Writes
 * are serialized on the calling thread and written atomically on {@link AtomicFiles}'s background
 * executor.
 */
public abstract class ProfileScopedStore {

    private static final String VERSION_KEY = "version";

    private final String fileName;
    private final int version;

    private volatile boolean dirty;
    private boolean loaded;
    private boolean loadFailed;
    private volatile int loadGeneration;

    protected ProfileScopedStore(String fileName, int version) {
        this.fileName = fileName;
        this.version = version;
    }

    protected abstract void writeTo(JsonObject root);

    protected abstract void readFrom(JsonObject root, int fileVersion);

    protected abstract void clearMemory();

    /** Marks this store as having unsaved changes. */
    protected final void markDirty() {
        dirty = true;
    }

    public final boolean isDirty() {
        return dirty;
    }

    public final boolean isLoaded() {
        return loaded;
    }

    /** Whether there is a file that could not be loaded, so that this stays empty and unloaded until the next try. */
    public final boolean hasLoadFailed() {
        return loadFailed;
    }

    public final String fileName() {
        return fileName;
    }

    public final void unload() {
        loadGeneration++;
        loaded = false;
        loadFailed = false;
        dirty = false;
        clearMemory();
    }

    /** Snapshot produced off-thread by {@link #readFromDisk(Path)} and applied on the client thread. */
    record DiskSnapshot(JsonObject root, boolean loadedWhenNoRoot) {}

    /**
     * Loads this store synchronously from {@code profileDir}. If the file is missing, starts empty
     * and marks loaded. If the file is corrupt, quarantines it to {@code .corrupt} and starts
     * empty. If that fails, the file cannot be read, or {@link #readFrom} throws, stays unloaded so a
     * later save cannot overwrite real data.
     */
    public final void load(Path profileDir) {
        applySnapshot(readFromDisk(profileDir));
    }

    /** Reads and parses the store JSON from disk (safe to run on the serialized I/O thread). */
    final DiskSnapshot readFromDisk(Path profileDir) {
        Path file = profileDir.resolve(fileName);
        if (!Files.exists(file)) {
            return new DiskSnapshot(null, true);
        }

        try {
            return new DiskSnapshot(AtomicFiles.readJson(file, AtomicFiles.prettyGson(), JsonObject.class), true);
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.error(
                    "Could not read {}; saving is disabled until the next load, to keep the file", file, e);
            return new DiskSnapshot(null, false);
        } catch (JsonParseException e) {
            SkyblockEnhancements.LOGGER.error("{} is damaged; quarantining and starting fresh", file, e);
            boolean quarantined = AtomicFiles.quarantine(file);
            if (!quarantined) {
                SkyblockEnhancements.LOGGER.error(
                        "Saving {} is disabled until the next load, to keep the broken file", fileName);
            }
            return new DiskSnapshot(null, quarantined);
        }
    }

    /** Applies a snapshot read by {@link #readFromDisk(Path)} on the client thread. */
    final void applySnapshot(DiskSnapshot snapshot) {
        unload();

        JsonObject root = snapshot.root();
        if (root == null) {
            loaded = snapshot.loadedWhenNoRoot();
            loadFailed = !loaded;
            return;
        }

        try {
            int fileVersion = root.has(VERSION_KEY) && root.get(VERSION_KEY).isJsonPrimitive()
                    ? root.get(VERSION_KEY).getAsInt()
                    : 0;
            readFrom(root, fileVersion);
        } catch (RuntimeException e) {
            SkyblockEnhancements.LOGGER.error(
                    "Failed to decode {}; saving is disabled until the next load", fileName, e);
            clearMemory();
            loadFailed = true;
            return;
        }

        loaded = true;
    }

    /**
     * Serializes the store if dirty and writes it asynchronously to {@code profileDir}.
     */
    public final void save(Path profileDir) {
        if (!dirty) {
            return;
        }
        if (!loaded) {
            SkyblockEnhancements.LOGGER.debug(
                    "Not saving {}: store is not loaded", fileName);
            return;
        }

        int generation = loadGeneration;
        dirty = false;

        JsonObject root = new JsonObject();
        root.addProperty(VERSION_KEY, version);
        String json;
        try {
            writeTo(root);
            json = AtomicFiles.prettyGson().toJson(root);
        } catch (RuntimeException e) {
            dirty = true;
            SkyblockEnhancements.LOGGER.error("Failed to serialize {}", fileName, e);
            return;
        }

        AtomicFiles.writeStringAsync(profileDir.resolve(fileName), json, e -> {
            if (loadGeneration == generation) {
                dirty = true;
            }
            SkyblockEnhancements.LOGGER.error("Failed to save {}", fileName, e);
        });
    }
}
