package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Ends a download when nothing arrives for a while, or when it takes far too long. Java itself would wait forever for a
 * connection that went silent.
 *
 * <p>Only the time spent waiting for the server counts as silence, not the time to read what arrived.
 */
final class StallGuard extends FilterInputStream {

    private final long silenceNanos;
    private final long endsAt;
    private final Duration silence;
    private volatile boolean waiting;
    private volatile long waitingSince;
    private volatile boolean closed;
    private volatile String problem;

    StallGuard(InputStream in, Duration silence, Duration total) {
        super(in);
        this.silence = silence;
        this.silenceNanos = silence.toNanos();
        this.endsAt = System.nanoTime() + total.toNanos();
        checkIn(Math.min(silenceNanos, total.toNanos()));
    }

    private void checkIn(long nanos) {
        CompletableFuture.delayedExecutor(nanos, TimeUnit.NANOSECONDS).execute(this::check);
    }

    private void check() {
        if (closed) {
            return;
        }
        long now = System.nanoTime();
        // The order matters, as waitingSince is written before waiting.
        long silentFor = waiting ? now - waitingSince : 0;
        if (silentFor >= silenceNanos) {
            stop("nothing arrived for " + silence.toMillis() + " ms");
        } else if (now - endsAt >= 0) {
            stop("the download took too long");
        } else {
            checkIn(Math.max(1, Math.min(silenceNanos - silentFor, endsAt - now)));
        }
    }

    private void stop(String reason) {
        problem = reason;
        try {
            in.close();
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.debug("Could not close a download that stopped", e);
        }
    }

    @Override
    public int read() throws IOException {
        byte[] one = new byte[1];
        return read(one, 0, 1) < 0 ? -1 : one[0] & 0xFF;
    }

    @Override
    public int read(byte[] bytes, int offset, int length) throws IOException {
        waitingSince = System.nanoTime();
        waiting = true;
        int count;
        try {
            count = in.read(bytes, offset, length);
        } catch (IOException e) {
            throw problem != null ? timeout(e) : e;
        } finally {
            waiting = false;
        }
        if (problem != null) {
            throw timeout(null); // A closed stream can also look like a complete one.
        }
        return count;
    }

    private HttpTimeoutException timeout(IOException cause) {
        HttpTimeoutException timeout = new HttpTimeoutException(problem);
        timeout.initCause(cause);
        return timeout;
    }

    @Override
    public void close() throws IOException {
        closed = true;
        super.close();
    }
}
