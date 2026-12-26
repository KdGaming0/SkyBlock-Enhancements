package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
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

    public final String fileName() {
        return fileName;
    }

    public final void unload() {
        loadGeneration++;
        loaded = false;
        dirty = false;
        clearMemory();
    }

    /**
     * Loads this store from {@code profileDir}. If the file is missing, starts empty and marks
     * loaded. If the file is corrupt, quarantines it to {@code .corrupt} and starts empty. If that
     * fails or {@link #readFrom} throws, stays unloaded so a later save cannot overwrite real data.
     */
    public final void load(Path profileDir) {
        loadGeneration++;
        loaded = false;
        dirty = false;
        clearMemory();

        Path file = profileDir.resolve(fileName);
        if (!Files.exists(file)) {
            loaded = true;
            return;
        }

        JsonObject root;
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (!parsed.isJsonObject()) {
                throw new IllegalStateException("Expected JSON object in " + fileName);
            }
            root = parsed.getAsJsonObject();
        } catch (Exception e) {
            SkyblockEnhancements.LOGGER.error("Could not read {}; quarantining and starting fresh", file, e);
            loaded = AtomicFiles.quarantine(file);
            if (!loaded) {
                SkyblockEnhancements.LOGGER.error(
                        "Saving {} is disabled until the next load, to keep the broken file", fileName);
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
            json = AtomicFiles.PRETTY_GSON.toJson(root);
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
