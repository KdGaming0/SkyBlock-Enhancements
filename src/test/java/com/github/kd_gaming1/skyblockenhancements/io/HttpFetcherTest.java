package com.github.kd_gaming1.skyblockenhancements.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Downloads;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.StatusException;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Version;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttpFetcherTest {

    private static final Duration LONG = Duration.ofSeconds(20);

    private final CountDownLatch finished = new CountDownLatch(1);
    private final ExecutorService handlers = Executors.newVirtualThreadPerTaskExecutor();
    private HttpServer server;
    private String root;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(handlers);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/slow")) {
                waitUntilFinished();
            }
            int status = path.startsWith("/status/") ? Integer.parseInt(path.substring(8)) : 200;
            byte[] body = path.getBytes(StandardCharsets.UTF_8);
            if (status == 429) {
                exchange.getResponseHeaders().add("Retry-After", "60");
            }
            try (exchange) {
                exchange.sendResponseHeaders(status, body.length);
                if (path.equals("/stalled")) {
                    exchange.getResponseBody().write(body, 0, 3);
                    exchange.getResponseBody().flush();
                    waitUntilFinished();
                    return;
                }
                if (path.equals("/trickle")) {
                    for (byte part : body) {
                        exchange.getResponseBody().write(part);
                        exchange.getResponseBody().flush();
                        pause();
                    }
                    return;
                }
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        root = "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
    }

    private static void pause() {
        try {
            Thread.sleep(200);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void waitUntilFinished() {
        try {
            finished.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @AfterEach
    void stopServer() {
        finished.countDown();
        server.stop(0);
        handlers.shutdownNow();
    }

    @Test
    void missingFilesHaveNotFailed() {
        Downloads downloads =
                HttpFetcher.getAll(List.of(root + "/a", root + "/b", root + "/status/404", root + "/status/500"), LONG);

        assertEquals(Map.of(root + "/a", "/a", root + "/b", "/b"), downloads.bodies());
        assertEquals(Set.of(root + "/status/500"), downloads.failed());
    }

    @Test
    void slowFilesFailWithoutTheOthers() {
        Downloads downloads = HttpFetcher.getAll(List.of(root + "/a", root + "/slow"), Duration.ofSeconds(2));

        assertEquals(Map.of(root + "/a", "/a"), downloads.bodies());
        assertEquals(Set.of(root + "/slow"), downloads.failed());
    }

    @Test
    void aFileThatStopsHalfwayFails() {
        assertTimeoutPreemptively(LONG, () -> assertThrows(
                HttpTimeoutException.class,
                () -> HttpFetcher.fetchStream(
                        root + "/stalled", Version.NONE, (reader, _) -> reader.readAllAsString(), Duration.ofMillis(500))));
    }

    @Test
    void aSlowFileThatKeepsArrivingIsNotStopped() throws Exception {
        // It takes longer than the limit, but is never silent for that long.
        assertEquals("/trickle", HttpFetcher.fetchStream(
                root + "/trickle", Version.NONE, (reader, _) -> reader.readAllAsString(), Duration.ofMillis(1_000)).value());
    }

    @Test
    void shutdownDoesNotWaitForDownloads() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        try (ExecutorService background = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<?> download = background.submit(() -> HttpFetcher.fetchStream(
                    root + "/stalled", Version.NONE, (reader, _) -> {
                        started.countDown();
                        return reader.readAllAsString();
                    }));
            assertTrue(started.await(LONG.toSeconds(), TimeUnit.SECONDS));

            assertTimeoutPreemptively(LONG, HttpFetcher::shutdown);
            assertThrows(ExecutionException.class, () -> download.get(LONG.toSeconds(), TimeUnit.SECONDS));
        }
    }

    @Test
    void saysHowLongToWait() {
        assertEquals(Duration.ofSeconds(60), failure("/status/429").retryAfter());
        assertEquals(Duration.ZERO, failure("/status/500").retryAfter());
    }

    private StatusException failure(String path) {
        return assertThrows(
                StatusException.class,
                () -> HttpFetcher.fetchStream(root + path, Version.NONE, (reader, _) -> reader.read()));
    }

    @Test
    void everythingFailsWithoutAConnection() {
        server.stop(0);

        Downloads downloads = HttpFetcher.getAll(List.of(root + "/a"), LONG);

        assertEquals(Map.of(), downloads.bodies());
        assertEquals(Set.of(root + "/a"), downloads.failed());
    }
}
