package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

/**
 * Atomic file writer with a single-threaded background executor and corrupt-file quarantine.
 *
 * <p>Writes go to {@code <target>.tmp} and are atomically moved into place (falling back to a
 * standard replace move if the filesystem does not support {@code ATOMIC_MOVE}). Temporary files
 * are always cleaned up in a {@code finally} block.
 */
public final class AtomicFiles {

    public static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Pattern SAFE_PATH_SEGMENT = Pattern.compile("^[a-zA-Z0-9_-]+$");
    private static final long AWAIT_TIMEOUT_SECONDS = 10;

    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "SkyblockEnhancements-Writer");
        thread.setDaemon(true);
        return thread;
    });

    private AtomicFiles() {}

    /** Registers a shutdown hook so pending background writes finish before the client exits. */
    public static void registerLifecycle() {
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> awaitWrites());
    }

    public static void writeJson(Path target, Object data) throws IOException {
        writeJson(target, data, PRETTY_GSON);
    }

    public static void writeJson(Path target, Object data, Gson gson) throws IOException {
        writeAtomically(target, tmp -> {
            try (BufferedWriter writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                gson.toJson(data, writer);
            }
        });
    }

    public static void writeString(Path target, String content) throws IOException {
        writeAtomically(target, tmp -> Files.writeString(tmp, content, StandardCharsets.UTF_8));
    }

    public static void writeBytes(Path target, byte[] bytes) throws IOException {
        writeAtomically(target, tmp -> Files.write(tmp, bytes));
    }

    /** Serializes {@code json} on the calling thread and writes it atomically in the background. */
    public static void writeStringAsync(Path target, String content, Consumer<Exception> onFailure) {
        WRITER.execute(() -> {
            try {
                writeString(target, content);
            } catch (IOException | RuntimeException e) {
                if (onFailure != null) {
                    onFailure.accept(e);
                } else {
                    SkyblockEnhancements.LOGGER.error("Failed to write {}", target, e);
                }
            }
        });
    }

    public static void writeStringAsync(Path target, String content) {
        writeStringAsync(target, content, null);
    }

    /** Blocks until every queued background write has finished. */
    public static void awaitWrites() {
        try {
            WRITER.submit(() -> {}).get(AWAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException e) {
            SkyblockEnhancements.LOGGER.warn("Pending file writes did not finish in time", e);
        }
    }

    /**
     * Moves a corrupt or unreadable file aside to {@code <filename>.corrupt} so the caller can
     * start fresh without losing the broken data for debugging. Returns {@code false} if the file is
     * still in place, in which case writing to it would destroy the only copy.
     */
    public static boolean quarantine(Path file) {
        if (!Files.exists(file)) {
            return true;
        }
        Path backup = file.resolveSibling(file.getFileName() + ".corrupt");
        try {
            Files.move(file, backup, REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.error("Could not quarantine {}", file, e);
            return false;
        }
    }

    /** Returns {@code true} if {@code segment} is a safe single directory/file name component. */
    public static boolean isSafePathSegment(String segment) {
        return segment != null && SAFE_PATH_SEGMENT.matcher(segment).matches();
    }

    private static void writeAtomically(Path target, TmpWriter writer) throws IOException {
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path tmp = Files.createTempFile(
                parent != null ? parent : Path.of("."),
                target.getFileName() + ".",
                ".tmp");
        try {
            writer.write(tmp);
            moveIntoPlace(tmp, target);
        } finally {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException e) {
                SkyblockEnhancements.LOGGER.debug("Could not delete temp file {}", tmp, e);
            }
        }
    }

    private static void moveIntoPlace(Path tmp, Path target) throws IOException {
        try {
            Files.move(tmp, target, REPLACE_EXISTING, ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, target, REPLACE_EXISTING);
        }
    }

    @FunctionalInterface
    private interface TmpWriter {
        void write(Path tmp) throws IOException;
    }
}
