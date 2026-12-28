package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * A JSON file with the player's data, which cannot be downloaded or made again. Remembers if it could not be used,
 * so that nothing is saved over it: a damaged file is moved aside first, and one that could not be read is kept.
 *
 * <p>Use it on one thread only.
 */
public final class JsonFile<T> {

    private final Path path;
    private final Gson gson;
    private final Class<T> type;
    /** It may be fine but could not be read, so it is left alone until it is read again. */
    private boolean unreadable;
    /** It is damaged and could not be moved aside yet. */
    private boolean damagedInPlace;

    public JsonFile(Path path, Gson gson, Class<T> type) {
        this.path = path;
        this.gson = gson;
        this.type = type;
    }

    /** Null if there is no file, or none that can be used. */
    public T readOrNull() {
        unreadable = false;
        damagedInPlace = false;
        if (Files.notExists(path)) {
            return null;
        }
        try {
            return AtomicFiles.readJson(path, gson, type);
        } catch (JsonParseException e) {
            SkyblockEnhancements.LOGGER.error("{} is damaged, so it is moved aside and starts over", path, e);
            moveAside();
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.error("Could not read {}, so it is kept and nothing is saved", path, e);
            unreadable = true;
        }
        return null;
    }

    /** For a file that can be read, but has nothing of use in it. */
    public void moveAside() {
        damagedInPlace = !AtomicFiles.quarantine(path);
    }

    /** Whether changes are lost when the game closes, to keep what is in the file. */
    public boolean isReadOnly() {
        return unreadable || damagedInPlace;
    }

    /** Ask this before every save. Tries again to move a damaged file aside. */
    public boolean canWrite() {
        if (damagedInPlace) {
            moveAside();
        }
        return !isReadOnly();
    }
}
