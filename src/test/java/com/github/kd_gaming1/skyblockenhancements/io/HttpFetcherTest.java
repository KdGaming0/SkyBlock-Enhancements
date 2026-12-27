package com.github.kd_gaming1.skyblockenhancements.io;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Downloads;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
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
                try {
                    finished.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            int status = path.startsWith("/status/") ? Integer.parseInt(path.substring(8)) : 200;
            byte[] body = path.getBytes(StandardCharsets.UTF_8);
            try (exchange) {
                exchange.sendResponseHeaders(status, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        root = "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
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
    void everythingFailsWithoutAConnection() {
        server.stop(0);

        Downloads downloads = HttpFetcher.getAll(List.of(root + "/a"), LONG);

        assertEquals(Map.of(), downloads.bodies());
        assertEquals(Set.of(root + "/a"), downloads.failed());
    }
}
