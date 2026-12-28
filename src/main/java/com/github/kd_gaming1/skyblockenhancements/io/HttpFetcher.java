package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;

/** Downloads text, and can skip it if nothing changed. Blocks, so never call it on the client thread. */
public final class HttpFetcher {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(15);
    /** Until the answer starts. Java does not count the time that the file itself takes. */
    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    /** For the file itself. Long enough for several megabytes over a slow connection. */
    private static final Duration BODY_LIMIT = Duration.ofMinutes(2);
    private static final int PARALLEL_DOWNLOADS = 8;
    private static final long MAX_RETRY_AFTER_SECONDS = Duration.ofDays(1).toSeconds();
    private static final String USER_AGENT = "SkyblockEnhancements";

    /** What identifies the version that is already saved. Either can be null. */
    public record Version(String etag, String lastModified) {
        public static final Version NONE = new Version(null, null);
    }

    /** The texts by link. {@code failed} has the links that may work another time, but not those that do not exist. */
    public record Downloads(Map<String, String> bodies, Set<String> failed) {}

    /** The server answered, but not with the file. */
    public static final class StatusException extends IOException {
        private final int status;
        private final Duration retryAfter;

        public StatusException(int status, Duration retryAfter) {
            super("HTTP " + status);
            this.status = status;
            this.retryAfter = retryAfter;
        }

        /** How long the server asked to wait before the next try, or zero if it did not say. */
        public Duration retryAfter() {
            return retryAfter;
        }
    }

    public record FetchResult(String body, Version version, boolean notModified) {
        public static final FetchResult NOT_MODIFIED = new FetchResult(null, Version.NONE, true);

        public FetchResult(String body, Version version) {
            this(body, version, false);
        }
    }

    /** Result of a streamed HTTP fetch that parsed directly from the response reader. */
    public record StreamResult<T>(T value, Version version, boolean notModified) {
        private static final StreamResult<?> NOT_MODIFIED = new StreamResult<>(null, Version.NONE, true);

        @SuppressWarnings("unchecked")
        public static <T> StreamResult<T> notModifiedResult() {
            return (StreamResult<T>) NOT_MODIFIED;
        }
    }

    @FunctionalInterface
    public interface StreamParser<T> {
        T parse(Reader reader, Version version) throws IOException;
    }

    private static volatile HttpClient sharedClient;

    private HttpFetcher() {}

    /** Lazily creates a shared client so streaming fetches reuse HTTP/2 & TLS connections without per-request selector threads. */
    private static HttpClient sharedClient() {
        HttpClient client = sharedClient;
        if (client != null) {
            return client;
        }
        synchronized (HttpFetcher.class) {
            client = sharedClient;
            if (client == null) {
                client = newClient();
                sharedClient = client;
            }
            return client;
        }
    }

    /** Stops the shared client and its downloads. Waiting for them, as {@code close()} does, would hold up the exit. */
    public static void shutdown() {
        HttpClient client;
        synchronized (HttpFetcher.class) {
            client = sharedClient;
            sharedClient = null;
        }
        if (client != null) {
            client.shutdownNow();
        }
    }

    /** Returns {@link FetchResult#NOT_MODIFIED} if {@code saved} is still current, or null on failure. */
    public static FetchResult getIfChanged(String url, Version saved) {
        StreamResult<String> result = getIfChangedStream(url, saved, (reader, _) -> readAll(reader));
        if (result == null) {
            return null;
        }
        return result.notModified()
                ? FetchResult.NOT_MODIFIED
                : new FetchResult(result.value(), result.version());
    }

    /**
     * Streams the response directly through optional gzip decompression into {@code parser},
     * avoiding full-body byte/string buffering for large payloads.
     */
    public static <T> StreamResult<T> getIfChangedStream(
            String url, Version saved, StreamParser<T> parser) {
        try {
            return fetchStream(url, saved, parser);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            SkyblockEnhancements.LOGGER.warn("Interrupted fetching {}", url);
            return null;
        } catch (Exception e) {
            SkyblockEnhancements.LOGGER.warn("GET request to {} failed: {}", url, e.toString());
            return null;
        }
    }

    /** Like {@link #getIfChangedStream}, for callers that need to know why it failed. */
    public static <T> StreamResult<T> fetchStream(String url, Version saved, StreamParser<T> parser)
            throws IOException, InterruptedException {
        return fetchStream(url, saved, parser, BODY_LIMIT);
    }

    static <T> StreamResult<T> fetchStream(String url, Version saved, StreamParser<T> parser, Duration bodyLimit)
            throws IOException, InterruptedException {
        return fetch(sharedClient(), url, saved, parser, bodyLimit);
    }

    /** Downloads several small files at once. Those that are not done within {@code limit} have failed. */
    public static Downloads getAll(Collection<String> urls, Duration limit) {
        List<String> links = List.copyOf(urls);
        Map<String, String> bodies = new HashMap<>();
        Set<String> failed = new HashSet<>();
        String problem = null;
        try (HttpClient http = newClient();
                ExecutorService downloads =
                        Executors.newFixedThreadPool(PARALLEL_DOWNLOADS, Thread.ofVirtual().factory())) {
            List<Callable<String>> tasks = links.stream()
                    .<Callable<String>>map(url ->
                            () -> fetch(http, url, Version.NONE, (reader, _) -> readAll(reader), BODY_LIMIT)
                                    .value())
                    .toList();
            List<Future<String>> results = downloads.invokeAll(tasks, limit.toMillis(), TimeUnit.MILLISECONDS);
            for (int i = 0; i < links.size(); i++) {
                Future<String> result = results.get(i);
                if (result.state() == Future.State.SUCCESS) {
                    bodies.put(links.get(i), result.resultNow());
                    continue;
                }
                Throwable error = result.state() == Future.State.FAILED ? result.exceptionNow() : null;
                if (!(error instanceof StatusException e && e.status == 404)) {
                    failed.add(links.get(i));
                    problem = error != null ? error.toString() : "not done within " + limit.toMillis() + " ms";
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            failed.addAll(links);
            problem = "interrupted";
        }
        if (!failed.isEmpty()) {
            SkyblockEnhancements.LOGGER.warn(
                    "Could not download {} of {} files, such as {}: {}",
                    failed.size(), links.size(), failed.iterator().next(), problem);
        }
        return new Downloads(bodies, failed);
    }

    private static HttpClient newClient() {
        return HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
    }

    private static <T> StreamResult<T> fetch(
            HttpClient http, String url, Version saved, StreamParser<T> parser, Duration bodyLimit)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", USER_AGENT)
                .header("Accept-Encoding", "gzip")
                .timeout(TIMEOUT)
                .GET();
        addIfPresent(request, "If-None-Match", saved.etag());
        addIfPresent(request, "If-Modified-Since", saved.lastModified());

        HttpResponse<InputStream> response = http.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
        int status = response.statusCode();
        try (InputStream raw = response.body()) {
            if (status == 304) {
                return StreamResult.notModifiedResult();
            }
            if (status < 200 || status >= 300) {
                throw new StatusException(status, retryAfter(response));
            }
            Version version = new Version(
                    response.headers().firstValue("ETag").orElse(null),
                    response.headers().firstValue("Last-Modified").orElse(null));
            boolean gzip = response.headers()
                    .firstValue("Content-Encoding")
                    .filter("gzip"::equalsIgnoreCase)
                    .isPresent();
            CompletableFuture<Void> done = closeAfter(raw, bodyLimit);
            try (InputStream decoded = gzip ? new GZIPInputStream(raw, 16_384) : raw;
                    Reader reader = new BufferedReader(
                            new InputStreamReader(decoded, StandardCharsets.UTF_8), 16_384)) {
                return new StreamResult<>(parser.parse(reader, version), version, false);
            } catch (IOException e) {
                if (done.isCompletedExceptionally()) {
                    HttpTimeoutException timeout =
                            new HttpTimeoutException("not done within " + bodyLimit.toMillis() + " ms");
                    timeout.initCause(e);
                    throw timeout;
                }
                throw e;
            } finally {
                done.complete(null);
            }
        }
    }

    /**
     * Closes the stream after {@code limit}, unless the result is completed before. A read that waits for a
     * connection that went silent then fails, instead of waiting forever.
     */
    private static CompletableFuture<Void> closeAfter(InputStream stream, Duration limit) {
        CompletableFuture<Void> done = new CompletableFuture<>();
        done.orTimeout(limit.toMillis(), TimeUnit.MILLISECONDS).whenComplete((_, timeout) -> {
            if (timeout != null) {
                try {
                    stream.close();
                } catch (IOException e) {
                    SkyblockEnhancements.LOGGER.debug("Could not close a download that took too long", e);
                }
            }
        });
        return done;
    }

    /** Only the form in seconds. The other form is a date, which would depend on the player's clock. */
    private static Duration retryAfter(HttpResponse<?> response) {
        String value = response.headers().firstValue("Retry-After").orElse("").strip();
        try {
            return Duration.ofSeconds(Math.clamp(Long.parseLong(value), 0, MAX_RETRY_AFTER_SECONDS));
        } catch (NumberFormatException e) {
            return Duration.ZERO;
        }
    }

    private static void addIfPresent(HttpRequest.Builder request, String header, String value) {
        if (value != null && !value.isBlank()) {
            request.header(header, value);
        }
    }

    private static String readAll(Reader reader) throws IOException {
        StringBuilder sb = new StringBuilder(8_192);
        char[] buf = new char[8_192];
        int n;
        while ((n = reader.read(buf)) >= 0) {
            sb.append(buf, 0, n);
        }
        return sb.toString();
    }
}
