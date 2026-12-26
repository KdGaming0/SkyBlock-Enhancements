package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * A regular expression for menu titles, and its last result, since a layout asks about the same title for
 * many buttons. Imported presets bring expressions from other people, and some of those would take forever.
 * They count as not matching once they are over a limit.
 */
final class MenuRegex {

    private static final int CACHE_MAX = 512;
    /** Far more characters read than any useful expression needs for a title. */
    private static final int MAX_STEPS = 50_000;

    private static final Map<String, MenuRegex> CACHE = new ConcurrentHashMap<>();
    private static final Runner RUNNER = new Runner(100, 3);

    /** Null if there is a mistake in it. */
    private final Pattern pattern;
    private final Runner runner;

    private String lastTitle;
    private boolean lastFound;
    /** The last search, which goes on in the background if it took too long. */
    private Future<Boolean> search;

    MenuRegex(String text, Runner runner) {
        this.pattern = compile(text);
        this.runner = runner;
    }

    static MenuRegex of(String text) {
        MenuRegex cached = CACHE.get(text);
        if (cached == null) {
            if (CACHE.size() >= CACHE_MAX) {
                CACHE.clear();
            }
            cached = new MenuRegex(text, RUNNER);
            CACHE.put(text, cached);
        }
        return cached;
    }

    private static Pattern compile(String text) {
        try {
            return Pattern.compile(text, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        } catch (PatternSyntaxException e) {
            return null;
        }
    }

    boolean isValid() {
        return pattern != null;
    }

    /** The answer for a title stays the same until another one is asked for, which a layout relies on. */
    synchronized boolean matches(String title) {
        if (pattern == null) {
            return false;
        }
        if (!title.equals(lastTitle)) {
            boolean busy = search != null && !search.isDone();
            lastFound = !busy && find(title);
            lastTitle = title;
        }
        return lastFound;
    }

    private boolean find(String title) {
        search = runner.run(
                () -> pattern.matcher(new LimitedText(title, new int[] {MAX_STEPS})).find(), pattern.pattern());
        return search != null && search.state() == Future.State.SUCCESS && search.resultNow();
    }

    /**
     * Searches on another thread and waits a moment for the result. Counting steps is not enough, because an
     * expression such as {@code (|)(|)(|)…(?!)} works without reading the title. A search cannot be stopped,
     * so after a few that took too long, no more are started until the game restarts. Only time that a search
     * really worked counts as too long, not a moment in which the whole game or computer was stuck.
     */
    static final class Runner {

        private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();
        private static final boolean HAS_CPU_TIME =
                THREADS.isThreadCpuTimeSupported() && THREADS.isThreadCpuTimeEnabled();
        /** How often to wait for a search that has hardly worked yet. */
        private static final int MAX_WAITS = 10;

        private final long limitMillis;
        private final int maxTimeouts;
        private int timeouts;
        private ExecutorService worker;
        private Thread thread;

        Runner(long limitMillis, int maxTimeouts) {
            this.limitMillis = limitMillis;
            this.maxTimeouts = maxTimeouts;
        }

        /** Null if there were too many timeouts. The search is still running if this was one. */
        synchronized Future<Boolean> run(Callable<Boolean> search, String name) {
            if (timeouts >= maxTimeouts) {
                return null;
            }
            if (worker == null) {
                worker = Executors.newSingleThreadExecutor(task ->
                        thread = Thread.ofPlatform().name("SBE menu regex").daemon().unstarted(task));
            }
            long cpuBefore = thread != null ? cpuNanos() : 0;
            Future<Boolean> result = worker.submit(search);
            try {
                await(result, cpuBefore);
            } catch (ExecutionException e) {
                // Too many steps, or too deep for the stack. The state of the result says that it failed.
            } catch (TimeoutException e) {
                timeouts++;
                worker.shutdown(); // The thread ends with this search, and the next one gets a new thread.
                worker = null;
                thread = null;
                SkyblockEnhancements.LOGGER.warn(
                        "The regular expression {} for menu titles takes too long{}",
                        name,
                        timeouts >= maxTimeouts ? ". No more are used until the game restarts" : "");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return result;
        }

        private void await(Future<Boolean> result, long cpuBefore)
                throws InterruptedException, ExecutionException, TimeoutException {
            for (int waits = 1; ; waits++) {
                try {
                    result.get(limitMillis, TimeUnit.MILLISECONDS);
                    return;
                } catch (TimeoutException e) {
                    // Half of it, since a busy thread never gets quite all of the time.
                    boolean worked = !HAS_CPU_TIME
                            || cpuNanos() - cpuBefore >= TimeUnit.MILLISECONDS.toNanos(limitMillis) / 2;
                    if (worked || waits >= MAX_WAITS) {
                        throw e;
                    }
                }
            }
        }

        /** Of all searches on the current thread. */
        private long cpuNanos() {
            return HAS_CPU_TIME ? Math.max(0, THREADS.getThreadCpuTime(thread.threadId())) : 0;
        }
    }

    private static final class TooManyStepsException extends RuntimeException {
        TooManyStepsException() {
            super(null, null, false, false);
        }
    }

    /** Stops a search that has read more than {@code stepsLeft[0]} characters. */
    private record LimitedText(CharSequence text, int[] stepsLeft) implements CharSequence {
        @Override
        public char charAt(int index) {
            if (--stepsLeft[0] < 0) {
                throw new TooManyStepsException();
            }
            return text.charAt(index);
        }

        @Override
        public int length() {
            return text.length();
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return new LimitedText(text.subSequence(start, end), stepsLeft);
        }

        @Override
        public String toString() {
            return text.toString();
        }
    }
}
