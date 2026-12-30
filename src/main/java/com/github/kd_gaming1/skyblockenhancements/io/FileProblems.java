package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.network.chat.Component;

/**
 * Tells the player in the chat when a file with their data could not be used, as soon as they are in a world.
 * {@link JsonFile} and {@link ProfileScopedStore} report here on their own, so nothing else has to.
 *
 * <p>Files are named by a translation key such as {@code skyblock_enhancements.file.slot_layouts}. The same key with
 * {@code .missing} is a sentence about what the player has to do without. Files without a name are only logged.
 */
public final class FileProblems {

    enum Problem {
        /** It was damaged and is kept under another name. */
        MOVED_ASIDE,
        /** It is left alone until the game restarts, and nothing is saved. */
        READ_ONLY,
        /** It is left alone until the profile loads again. */
        NOT_LOADED,
        NOT_SAVED
    }

    record Report(Problem problem, String nameKey, Path file) {}

    private static final Set<Report> PENDING = new LinkedHashSet<>();
    /** Files that could not be saved the last time, so that this is said once and not after every change. */
    private static final Set<Path> UNSAVED = new HashSet<>();

    private FileProblems() {}

    public static void registerLifecycle() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null) {
                takeAll().forEach(FileProblems::tell);
            }
        });
    }

    private static void tell(Report report) {
        HudFeedback.sendError(
                "skyblock_enhancements.file_problem." + report.problem().name().toLowerCase(Locale.ROOT),
                Component.translatable(report.nameKey()),
                Component.translatable(report.nameKey() + ".missing"),
                report.file().getFileName().toString());
    }

    static synchronized List<Report> takeAll() {
        if (PENDING.isEmpty()) {
            return List.of();
        }
        List<Report> reports = List.copyOf(PENDING);
        PENDING.clear();
        return reports;
    }

    /** Can be called on any thread. {@code nameKey} is null for files that are only logged. */
    static synchronized void report(Problem problem, String nameKey, Path file) {
        if (nameKey != null) {
            PENDING.add(new Report(problem, nameKey, file));
        }
    }

    /** Writes the file in the background, and runs {@code onFailure} on the writer thread if that does not work. */
    static void save(Path file, String json, String nameKey, Runnable onFailure) {
        AtomicFiles.executeAsync(() -> {
            try {
                AtomicFiles.writeString(file, json);
                onSaved(file);
            } catch (IOException | RuntimeException e) {
                onFailure.run();
                onNotSaved(file, nameKey, e);
            }
        });
    }

    private static synchronized void onSaved(Path file) {
        UNSAVED.remove(file);
    }

    /** {@code cause} is null if it was not tried, to keep what is in the file. */
    static synchronized void onNotSaved(Path file, String nameKey, Exception cause) {
        if (UNSAVED.add(file)) {
            SkyblockEnhancements.LOGGER.error("Could not save {}", file, cause);
            report(Problem.NOT_SAVED, nameKey, file);
        }
    }
}
