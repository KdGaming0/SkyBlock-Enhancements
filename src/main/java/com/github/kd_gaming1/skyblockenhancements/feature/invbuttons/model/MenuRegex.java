package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * A regular expression for menu titles, with a small recent-title cache so switching between menus
 * does not re-evaluate patterns. Imported presets bring expressions from other people, and some of
 * those would take forever; they count as not matching once they exceed the step or time limit.
 */
public final class MenuRegex {

    private static final int CACHE_MAX = 512;
    private static final int TITLE_CACHE_SIZE = 16;
    /** Far more characters read than any useful expression needs for a title. */
    private static final int MAX_STEPS = 50_000;

    private static final Map<String, MenuRegex> CACHE = new ConcurrentHashMap<>();
    private static final Runner RUNNER = new Runner(100, 3);

    /** Null if there is a mistake in it. */
    private final Pattern pattern;
    private final Runner runner;

    // Small ring buffer of recent title -> match results so alternating menus stay O(1) zero-alloc.
    private final String[] cachedTitles = new String[TITLE_CACHE_SIZE];
    private final boolean[] cachedResults = new boolean[TITLE_CACHE_SIZE];
    private int cachedCount;
    private int nextCacheSlot;
    /** The last search, which goes on in the background if it took too long. Null once its result is saved. */
    private Future<Boolean> search;
    private String searchTitle;
    /** Has no result yet, and counts as not matching until another title is asked for. */
    private String unfinishedTitle;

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

    /** Clears cached compiled patterns and their recent-title caches (e.g. on disconnect). */
    public static void clearCache() {
        CACHE.clear();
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

    /**
     * Whether it is found in {@code title}. Only the results of finished searches are kept. The answer for a
     * title still stays the same until another one is asked for, which a layout relies on.
     */
    synchronized boolean matches(String title) {
        if (pattern == null) {
            return false;
        }
        saveFinishedSearch();
        if (title.equals(unfinishedTitle)) {
            return false;
        }
        unfinishedTitle = null;
        for (int i = 0; i < cachedCount; i++) {
            if (cachedTitles[i].equals(title)) {
                return cachedResults[i];
            }
        }
        if (search == null) {
            search = runner.run(() -> pattern.matcher(new LimitedText(title)).find(), pattern.pattern());
            if (search == null) {
                return false; // No more searches until the game restarts.
            }
            searchTitle = title;
            if (search.isDone()) {
                return saveFinishedSearch();
            }
        }
        unfinishedTitle = title;
        return false;
    }

    /** Returns whether the search found something. One that failed counts as not matching. */
    private boolean saveFinishedSearch() {
        if (search == null || !search.isDone()) {
            return false;
        }
        boolean found = search.state() == Future.State.SUCCESS && search.resultNow();
        cachedTitles[nextCacheSlot] = searchTitle;
        cachedResults[nextCacheSlot] = found;
        nextCacheSlot = (nextCacheSlot + 1) % TITLE_CACHE_SIZE;
        cachedCount = Math.min(cachedCount + 1, TITLE_CACHE_SIZE);
        search = null;
        searchTitle = null;
        return found;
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
        private static final long IDLE_TIMEOUT_SECONDS = 30L;

        private final long limitMillis;
        private final int maxTimeouts;
        private int timeouts;
        private ThreadPoolExecutor worker;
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
                ThreadPoolExecutor exec = new ThreadPoolExecutor(
                        1,
                        1,
                        IDLE_TIMEOUT_SECONDS,
                        TimeUnit.SECONDS,
                        new LinkedBlockingQueue<>(),
                        task -> thread = Thread.ofPlatform().name("SBE menu regex").daemon().unstarted(task));
                exec.allowCoreThreadTimeOut(true);
                worker = exec;
            }
            Thread currentThread = thread;
            long cpuBefore = (currentThread != null && currentThread.isAlive()) ? cpuNanos(currentThread) : 0;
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
                    Thread currentThread = thread;
                    boolean worked = !HAS_CPU_TIME
                            || currentThread == null
                            || cpuNanos(currentThread) - cpuBefore
                                    >= TimeUnit.MILLISECONDS.toNanos(limitMillis) / 2;
                    if (worked || waits >= MAX_WAITS) {
                        throw e;
                    }
                }
            }
        }

        /** Of all searches on the current thread. */
        private long cpuNanos(Thread currentThread) {
            return HAS_CPU_TIME ? Math.max(0, THREADS.getThreadCpuTime(currentThread.threadId())) : 0;
        }
    }

    private static final class TooManyStepsException extends RuntimeException {
        TooManyStepsException() {
            super(null, null, false, false);
        }
    }

    /** Stops a search that has read more than {@link #MAX_STEPS} characters. */
    private static final class LimitedText implements CharSequence {
        private final CharSequence text;
        private int stepsLeft;

        LimitedText(CharSequence text) {
            this(text, MAX_STEPS);
        }

        private LimitedText(CharSequence text, int stepsLeft) {
            this.text = text;
            this.stepsLeft = stepsLeft;
        }

        @Override
        public char charAt(int index) {
            if (--stepsLeft < 0) {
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
