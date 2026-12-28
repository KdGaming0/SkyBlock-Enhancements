package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.StatusException;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.StreamResult;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Version;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;

/**
 * One price list, downloaded in the background when it is needed and old enough. After a failure the prices
 * from before stay, and each further try waits longer.
 *
 * <p>Use it on the client thread only.
 */
public final class PriceSource<T> {

    private static final long FIRST_RETRY_MILLIS = Duration.ofSeconds(30).toMillis();
    private static final long LAST_RETRY_MILLIS = Duration.ofMinutes(30).toMillis();

    @FunctionalInterface
    public interface Download<T> {
        StreamResult<T> get(Version saved) throws IOException, InterruptedException;
    }

    /** {@code checkedAt} is when it was last known to be current, in milliseconds since 1970. */
    public record Snapshot<T>(T value, Version version, long checkedAt) {}

    /** Keeps the list between game starts. Called in the background, and must not throw. */
    public interface Store<T> {
        /** Null if there is none. */
        Snapshot<T> read();

        void write(Snapshot<T> snapshot);

        static <T> Store<T> none() {
            return new Store<>() {
                @Override
                public Snapshot<T> read() {
                    return null;
                }

                @Override
                public void write(Snapshot<T> snapshot) {}
            };
        }
    }

    private final String name;
    private final Download<T> download;
    private final Store<T> store;
    private final long intervalMillis;
    private final Executor background;
    private final Executor clientThread;
    private final LongSupplier clock;

    private Snapshot<T> snapshot;
    private boolean loading;
    private int failures;
    private long nextTryAt;
    private int revision;
    private int generation;
    /** Whether the saved list has to be read again, for which there is no need to wait. */
    private boolean cleared;

    public PriceSource(
            String name,
            Download<T> download,
            Store<T> store,
            Duration interval,
            Executor background,
            Executor clientThread,
            LongSupplier clock) {
        this.name = name;
        this.download = download;
        this.store = store;
        this.intervalMillis = interval.toMillis();
        this.background = background;
        this.clientThread = clientThread;
        this.clock = clock;
    }

    /** Null until the first list is there. */
    T value() {
        return snapshot != null ? snapshot.value() : null;
    }

    /** 0 if there is no list yet. */
    long checkedAt() {
        return snapshot != null ? snapshot.checkedAt() : 0;
    }

    /** Whether the last try failed, so that the prices are older than they should be. */
    boolean isOutdated() {
        return snapshot != null && failures > 0;
    }

    /** Whether the first list is on its way. Not while trying again after a failure. */
    boolean isLoading() {
        return snapshot == null && loading && failures == 0;
    }

    /** Whether there is still no list although it was tried. */
    boolean isUnavailable() {
        return snapshot == null && failures > 0;
    }

    /** Goes up whenever one of the above changes. */
    int revision() {
        return revision;
    }

    /** Cheap check so callers can avoid work when no refresh is due. */
    boolean isDue() {
        return isDue(clock.getAsLong());
    }

    /** Cheap check with a caller-supplied timestamp (avoids repeated clock calls on hot paths). */
    boolean isDue(long now) {
        return !loading && (cleared || now >= nextTryAt);
    }

    /** Cheap if there is nothing to do, so it can be called for every frame of a tooltip. */
    void refreshIfDue() {
        refreshIfDue(clock.getAsLong());
    }

    void refreshIfDue(long now) {
        if (!isDue(now)) {
            return;
        }
        loading = true;
        cleared = false;
        boolean canDownload = now >= nextTryAt;
        int gen = generation;
        Snapshot<T> current = snapshot;
        background.execute(() -> load(current, gen, canDownload));
    }

    /**
     * Drops the list, and the result of a download that is still running. After a failure the next one still has to
     * wait, as the server may have asked for that.
     */
    void clear() {
        generation++;
        cleared = true;
        if (failures == 0) {
            nextTryAt = 0;
        }
        if (snapshot != null) {
            snapshot = null;
            revision++;
        }
    }

    private void load(Snapshot<T> current, int gen, boolean canDownload) {
        try {
            if (current == null) {
                current = store.read();
                if (current != null) {
                    Snapshot<T> saved = current;
                    long age = clock.getAsLong() - saved.checkedAt();
                    if (age >= 0 && age < intervalMillis) {
                        clientThread.execute(() -> succeed(saved, gen));
                        return;
                    }
                    clientThread.execute(() -> publish(saved, gen));
                }
            }
            if (!canDownload) {
                clientThread.execute(() -> loading = false);
                return;
            }
            StreamResult<T> result = download.get(current != null ? current.version() : Version.NONE);
            if (result.notModified() && current == null) {
                throw new IOException("Got no list although there was none before");
            }
            Snapshot<T> updated = result.notModified()
                    ? new Snapshot<>(current.value(), current.version(), clock.getAsLong())
                    : new Snapshot<>(result.value(), result.version(), clock.getAsLong());
            store.write(updated);
            clientThread.execute(() -> succeed(updated, gen));
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            SkyblockEnhancements.LOGGER.warn("Could not update the {} prices: {}", name, e.toString());
            long asked = e instanceof StatusException status ? status.retryAfter().toMillis() : 0;
            clientThread.execute(() -> fail(asked));
        }
    }

    private void publish(Snapshot<T> updated, int gen) {
        if (gen != generation) {
            return;
        }
        snapshot = updated;
        revision++;
    }

    private void succeed(Snapshot<T> updated, int gen) {
        loading = false;
        failures = 0;
        nextTryAt = gen == generation ? updated.checkedAt() + intervalMillis : 0;
        publish(updated, gen);
    }

    private void fail(long askedMillis) {
        loading = false;
        long wait = Math.min(LAST_RETRY_MILLIS, FIRST_RETRY_MILLIS << Math.min(failures, 10));
        failures++;
        nextTryAt = clock.getAsLong() + Math.max(wait, askedMillis);
        revision++;
    }
}
