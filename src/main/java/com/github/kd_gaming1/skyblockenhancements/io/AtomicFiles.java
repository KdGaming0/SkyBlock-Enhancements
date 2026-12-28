package com.github.kd_gaming1.skyblockenhancements.io;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

/**
 * Atomic file writer with a lazily-created single-threaded background executor (whose thread exits
 * when idle) and corrupt-file quarantine.
 *
 * <p>Writes go to {@code <target>.tmp} and are atomically moved into place (falling back to a
 * standard replace move if the filesystem does not support {@code ATOMIC_MOVE}). Temporary files
 * are always cleaned up in a {@code finally} block.
 */
public final class AtomicFiles {

    private static final long AWAIT_TIMEOUT_SECONDS = 10;
    private static final long IDLE_TIMEOUT_SECONDS = 30;
    private static final int READ_ATTEMPTS = 3;
    private static final long READ_RETRY_MILLIS = 100;

    private static volatile ThreadPoolExecutor writer;

    private static final class PrettyGsonHolder {
        static final Gson INSTANCE = new GsonBuilder().setPrettyPrinting().create();
    }

    private AtomicFiles() {}

    /** Lazily initialized pretty-printing Gson instance so startup pays zero Gson cost if unused. */
    public static Gson prettyGson() {
        return PrettyGsonHolder.INSTANCE;
    }

    private static ThreadPoolExecutor writer() {
        ThreadPoolExecutor exec = writer;
        if (exec != null) {
            return exec;
        }
        synchronized (AtomicFiles.class) {
            exec = writer;
            if (exec == null) {
                exec = new ThreadPoolExecutor(
                        1,
                        1,
                        IDLE_TIMEOUT_SECONDS,
                        TimeUnit.SECONDS,
                        new LinkedBlockingQueue<>(),
                        runnable -> {
                            Thread thread = new Thread(runnable, "SkyblockEnhancements-Writer");
                            thread.setDaemon(true);
                            return thread;
                        });
                exec.allowCoreThreadTimeOut(true);
                writer = exec;
            }
            return exec;
        }
    }

    /** Registers a shutdown hook so pending background writes finish and shared HTTP resources close before exit. */
    public static void registerLifecycle() {
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            awaitWrites();
            HttpFetcher.shutdown();
        });
    }

    public static void writeJson(Path target, Object data) throws IOException {
        writeJson(target, data, prettyGson());
    }

    public static void writeJson(Path target, Object data, Gson gson) throws IOException {
        writeAtomically(target, tmp -> {
            try (BufferedWriter out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                gson.toJson(data, out);
            }
        });
    }

    public static void writeString(Path target, String content) throws IOException {
        writeAtomically(target, tmp -> Files.writeString(tmp, content, StandardCharsets.UTF_8));
    }

    public static void writeBytes(Path target, byte[] bytes) throws IOException {
        writeAtomically(target, tmp -> Files.write(tmp, bytes));
    }

    /** Reads a text file. Tries a few times, since another program can lock it for a moment. */
    public static String readString(Path file) throws IOException {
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

    /**
     * Reads a JSON file, which is never null. How it fails says what to do with the file, for all files that
     * cannot be downloaded or made again.
     *
     * @throws JsonParseException if it is damaged: empty, not text, or not the expected JSON. Move it aside with
     *     {@link #quarantine} and start over.
     * @throws IOException if it could not be read now, but may be fine. Keep it, and do not save over it.
     */
    public static <T> T readJson(Path file, Gson gson, Class<T> type) throws IOException {
        T value;
        try {
            value = gson.fromJson(readString(file), type);
        } catch (CharacterCodingException | RuntimeException e) {
            throw new JsonParseException(file + " is damaged", e);
        }
        if (value == null) {
            throw new JsonParseException(file + " is empty");
        }
        return value;
    }

    /** Runs a task on the serialized background I/O thread (FIFO-ordered with all async writes). */
    public static void executeAsync(Runnable task) {
        writer().execute(task);
    }

    /** Serializes {@code json} on the calling thread and writes it atomically in the background. */
    public static void writeStringAsync(Path target, String content, Consumer<Exception> onFailure) {
        writer().execute(() -> {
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

    /** Blocks until every queued background write has finished. No-op if no async I/O ever ran. */
    public static void awaitWrites() {
        ThreadPoolExecutor exec = writer;
        if (exec == null) {
            return;
        }
        try {
            exec.submit(() -> {}).get(AWAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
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
        if (segment == null || segment.isEmpty()) {
            return false;
        }
        for (int i = 0, len = segment.length(); i < len; i++) {
            char c = segment.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9')
                    || c == '_'
                    || c == '-';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    /** Atomically moves {@code tmp} onto {@code target}, falling back to non-atomic replace. */
    public static void moveIntoPlace(Path tmp, Path target) throws IOException {
        try {
            Files.move(tmp, target, REPLACE_EXISTING, ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, target, REPLACE_EXISTING);
        }
    }

    private static void writeAtomically(Path target, TmpWriter tmpWriter) throws IOException {
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path tmp = Files.createTempFile(
                parent != null ? parent : Path.of("."),
                target.getFileName() + ".",
                ".tmp");
        try {
            tmpWriter.write(tmp);
            moveIntoPlace(tmp, target);
        } finally {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException e) {
                SkyblockEnhancements.LOGGER.debug("Could not delete temp file {}", tmp, e);
            }
        }
    }

    @FunctionalInterface
    private interface TmpWriter {
        void write(Path tmp) throws IOException;
    }
}
