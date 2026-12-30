package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.io.FileProblems.Problem;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * A JSON file with something that cannot be downloaded again. Remembers if it could not be used, so that nothing is
 * saved over it: a damaged file is moved aside first, and one that could not be read is kept.
 *
 * <p>Use it on one thread only. Files for each SkyBlock profile are a {@link ProfileScopedStore} instead.
 */
public final class JsonFile<T> {

    private final Path path;
    private final Gson gson;
    private final Class<T> type;
    /** Null if problems are only logged. */
    private final String nameKey;
    /** It may be fine but could not be read, so it is left alone until it is read again. */
    private boolean unreadable;
    /** It is damaged and could not be moved aside yet. */
    private boolean damagedInPlace;

    private JsonFile(Path path, Gson gson, Class<T> type, String nameKey) {
        this.path = path;
        this.gson = gson;
        this.type = type;
        this.nameKey = nameKey;
    }

    /**
     * For everything the player made or chose. They are told in the chat if it cannot be loaded or saved.
     * {@code nameKey} is what the file is called there, see {@link FileProblems}.
     */
    public static <T> JsonFile<T> playerData(Path path, Gson gson, Class<T> type, String nameKey) {
        return new JsonFile<>(path, gson, type, Objects.requireNonNull(nameKey, "nameKey"));
    }

    /** For what the player would not miss. Problems are only in the log file. */
    public static <T> JsonFile<T> logOnly(Path path, Gson gson, Class<T> type) {
        return new JsonFile<>(path, gson, type, null);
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
            FileProblems.report(Problem.READ_ONLY, nameKey, path);
        }
        return null;
    }

    /** For a file that can be read, but has nothing of use in it. */
    public void moveAside() {
        damagedInPlace = !AtomicFiles.quarantine(path);
        FileProblems.report(damagedInPlace ? Problem.READ_ONLY : Problem.MOVED_ASIDE, nameKey, path);
    }

    /** Whether changes are lost when the game closes, to keep what is in the file. */
    public boolean isReadOnly() {
        return unreadable || damagedInPlace;
    }

    /** Saves in the background, unless that would destroy what is in the file. */
    public void save(T value) {
        if (damagedInPlace) {
            damagedInPlace = !AtomicFiles.quarantine(path); // Maybe it works now.
        }
        if (isReadOnly()) {
            FileProblems.onNotSaved(path, nameKey, null);
            return;
        }
        FileProblems.save(path, gson.toJson(value, type), nameKey, () -> {});
    }
}
