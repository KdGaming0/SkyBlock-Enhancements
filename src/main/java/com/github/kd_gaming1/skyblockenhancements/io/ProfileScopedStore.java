package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.io.FileProblems.Problem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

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
    private final String nameKey;

    private volatile boolean dirty;
    private boolean loaded;
    private boolean loadFailed;
    private volatile int loadGeneration;

    /** {@code nameKey} is what the player is told if there is a problem with the file, see {@link FileProblems}. */
    protected ProfileScopedStore(String fileName, int version, String nameKey) {
        this.fileName = fileName;
        this.version = version;
        this.nameKey = Objects.requireNonNull(nameKey, "nameKey");
    }

    protected abstract void writeTo(JsonObject root);

    protected abstract void readFrom(JsonObject root, int fileVersion);

    protected abstract void clearMemory();

    /** Called after every load that worked, also if there was no file yet and {@link #readFrom} was not called. */
    protected void onLoaded() {}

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
    record DiskSnapshot(Path file, JsonObject root, boolean loadedWhenNoRoot) {}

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
            return new DiskSnapshot(file, null, true);
        }

        try {
            JsonObject root = AtomicFiles.readJson(file, AtomicFiles.prettyGson(), JsonObject.class);
            return new DiskSnapshot(file, root, true);
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.error(
                    "Could not read {}; saving is disabled until the next load, to keep the file", file, e);
            return new DiskSnapshot(file, null, false);
        } catch (JsonParseException e) {
            SkyblockEnhancements.LOGGER.error("{} is damaged; quarantining and starting fresh", file, e);
            boolean quarantined = AtomicFiles.quarantine(file);
            if (quarantined) { // Said here, since it is not found again if this load is dropped for another one.
                FileProblems.report(Problem.MOVED_ASIDE, nameKey, file);
            } else {
                SkyblockEnhancements.LOGGER.error(
                        "Saving {} is disabled until the next load, to keep the broken file", fileName);
            }
            return new DiskSnapshot(file, null, quarantined);
        }
    }

    /** Applies a snapshot read by {@link #readFromDisk(Path)} on the client thread. */
    final void applySnapshot(DiskSnapshot snapshot) {
        unload();

        JsonObject root = snapshot.root();
        if (root == null) {
            loaded = snapshot.loadedWhenNoRoot();
            if (loaded) {
                onLoaded();
            } else {
                onLoadFailed(snapshot.file());
            }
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
            onLoadFailed(snapshot.file());
            return;
        }

        loaded = true;
        onLoaded();
    }

    private void onLoadFailed(Path file) {
        loadFailed = true;
        FileProblems.report(Problem.NOT_LOADED, nameKey, file);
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

        FileProblems.save(profileDir.resolve(fileName), json, nameKey, () -> {
            if (loadGeneration == generation) {
                dirty = true;
            }
        });
    }
}
