package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.ItemInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceSource.Snapshot;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.StatusException;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.StreamResult;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Version;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PriceSourceTest {

    private static final Duration INTERVAL = Duration.ofMinutes(5);
    private static final Version FIRST = new Version("first", null);

    private final List<Version> requests = new ArrayList<>();
    private final Deque<Object> answers = new ArrayDeque<>();
    private long now = 1_000_000;

    @Test
    void waitsForTheIntervalAndSendsTheVersion() {
        PriceSource<String> source = source(PriceSource.Store.none());
        answers.add(new StreamResult<>("a", FIRST, false));
        source.refreshIfDue();
        assertEquals("a", source.value());

        source.refreshIfDue();
        now += INTERVAL.toMillis() - 1;
        source.refreshIfDue();
        assertEquals(1, requests.size());

        now++;
        answers.add(StreamResult.notModifiedResult());
        source.refreshIfDue();
        assertEquals(List.of(Version.NONE, FIRST), requests);
        assertEquals("a", source.value());
        assertEquals(now, source.checkedAt());
    }

    @Test
    void failuresKeepThePricesAndWaitLongerEachTime() {
        PriceSource<String> source = source(PriceSource.Store.none());
        answers.add(new StreamResult<>("a", FIRST, false));
        source.refreshIfDue();
        now += INTERVAL.toMillis();

        for (int seconds : new int[] {30, 60, 120}) {
            answers.add(new IOException("offline"));
            source.refreshIfDue();
            assertEquals("a", source.value());
            assertTrue(source.isOutdated());
            assertWaits(source, Duration.ofSeconds(seconds));
        }

        answers.add(new StreamResult<>("b", FIRST, false));
        source.refreshIfDue();
        assertEquals("b", source.value());
        assertFalse(source.isOutdated());
    }

    @Test
    void waitsAsLongAsTheServerAsks() {
        PriceSource<String> source = source(PriceSource.Store.none());
        answers.add(new StatusException(429, Duration.ofHours(2)));
        source.refreshIfDue();

        assertNull(source.value());
        assertTrue(source.isUnavailable());
        assertWaits(source, Duration.ofHours(2));
    }

    @Test
    void freshSavedPricesNeedNoDownload() {
        MemoryStore store = new MemoryStore();
        store.saved = new Snapshot<>("saved", FIRST, now - INTERVAL.toMillis() + 10);
        PriceSource<String> source = source(store);
        source.refreshIfDue();
        assertEquals("saved", source.value());
        assertEquals(0, requests.size());

        now += 10;
        answers.add(new StreamResult<>("new", FIRST, false));
        source.refreshIfDue();
        assertEquals("new", source.value());
        assertEquals("new", store.saved.value());
    }

    @Test
    void oldSavedPricesAreUsedWhileOffline() {
        MemoryStore store = new MemoryStore();
        store.saved = new Snapshot<>("saved", FIRST, 0);
        PriceSource<String> source = source(store);
        now += INTERVAL.toMillis();
        answers.add(new IOException("offline"));
        source.refreshIfDue();

        assertEquals("saved", source.value());
        assertEquals(List.of(FIRST), requests);
    }

    @Test
    void savedListsSurviveARestart(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("data/item_prices.json");
        PriceFile<ItemInfo> store = new PriceFile<>(file, ItemInfo.class);
        assertNull(store.read());

        Snapshot<Map<String, ItemInfo>> snapshot = new Snapshot<>(
                Map.of("INK_SACK:3", new ItemInfo(0.5, 0, List.of(Map.of("GEM", 2)), true)),
                new Version(null, "yesterday"), 42);
        store.write(snapshot);
        assertEquals(snapshot, store.read());

        for (String damaged : List.of(
                "{\"values\":", "{\"values\":{\"A\":null}}", "{\"values\":{\"A\":{\"stars\":[null]}}}")) {
            Files.writeString(file, damaged);
            assertNull(store.read(), damaged);
        }
    }

    @Test
    void clearDropsSnapshotAndIgnoresInFlightResult() {
        List<Runnable> pendingClient = new ArrayList<>();
        PriceSource<String> source = new PriceSource<>(
                "test",
                _ -> new StreamResult<>("stale", FIRST, false),
                PriceSource.Store.none(),
                INTERVAL,
                Runnable::run,
                pendingClient::add,
                () -> now);

        source.refreshIfDue();
        assertEquals(1, pendingClient.size());

        // Clear before the in-flight load finishes publishing on the client thread.
        source.clear();
        pendingClient.forEach(Runnable::run);
        assertNull(source.value());
        assertFalse(source.isUnavailable());

        // Subsequent refresh works normally.
        pendingClient.clear();
        source.refreshIfDue();
        pendingClient.forEach(Runnable::run);
        assertEquals("stale", source.value());

        source.clear();
        assertNull(source.value());
    }

    @Test
    void clearingDoesNotShortenTheWaitTheServerAskedFor() {
        PriceSource<String> source = source(PriceSource.Store.none());
        answers.add(new StatusException(429, Duration.ofHours(2)));
        source.refreshIfDue();

        source.clear();
        assertTrue(source.isUnavailable());
        assertWaits(source, Duration.ofHours(2));
    }

    @Test
    void savedPricesComeBackRightAwayWhileADownloadHasToWait() {
        MemoryStore store = new MemoryStore();
        store.saved = new Snapshot<>("saved", FIRST, 0);
        PriceSource<String> source = source(store);
        now += INTERVAL.toMillis();
        answers.add(new StatusException(429, Duration.ofHours(2)));
        source.refreshIfDue();

        source.clear();
        assertNull(source.value());
        source.refreshIfDue();
        assertEquals("saved", source.value());
        assertTrue(source.isOutdated());
        assertWaits(source, Duration.ofHours(2));
    }

    @Test
    void aFailureAfterClearingStillHasToWait() {
        List<Runnable> pendingClient = new ArrayList<>();
        PriceSource<String> source = new PriceSource<>(
                "test",
                _ -> {
                    throw new StatusException(429, Duration.ofHours(2));
                },
                PriceSource.Store.none(),
                INTERVAL,
                Runnable::run,
                pendingClient::add,
                () -> now);
        source.refreshIfDue();
        source.clear();
        assertFalse(source.isDue()); // No second download beside the one that is still running.
        pendingClient.forEach(Runnable::run);

        source.refreshIfDue(); // Only looks for a saved list.
        pendingClient.removeFirst();
        pendingClient.forEach(Runnable::run);
        assertFalse(source.isDue());
        now += Duration.ofHours(2).toMillis();
        assertTrue(source.isDue());
    }

    /** Checks that nothing is requested before {@code wait} is over, and moves the clock there. */
    private void assertWaits(PriceSource<String> source, Duration wait) {
        int before = requests.size();
        now += wait.toMillis() - 1;
        source.refreshIfDue();
        assertEquals(before, requests.size());
        now++;
    }

    @SuppressWarnings("unchecked")
    private PriceSource<String> source(PriceSource.Store<String> store) {
        return new PriceSource<>(
                "test",
                saved -> {
                    requests.add(saved);
                    Object answer = answers.remove();
                    if (answer instanceof IOException e) {
                        throw e;
                    }
                    return (StreamResult<String>) answer;
                },
                store, INTERVAL, Runnable::run, Runnable::run, () -> now);
    }

    private static final class MemoryStore implements PriceSource.Store<String> {
        private Snapshot<String> saved;

        @Override
        public Snapshot<String> read() {
            return saved;
        }

        @Override
        public void write(Snapshot<String> snapshot) {
            saved = snapshot;
        }
    }
}
