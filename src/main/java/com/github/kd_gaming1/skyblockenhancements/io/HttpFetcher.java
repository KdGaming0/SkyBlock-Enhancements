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
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;

/** Downloads text, and can skip it if nothing changed. Blocks, so never call it on the client thread. */
public final class HttpFetcher {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final int PARALLEL_DOWNLOADS = 8;
    private static final String USER_AGENT = "SkyblockEnhancements";

    /** What identifies the version that is already saved. Either can be null. */
    public record Version(String etag, String lastModified) {
        public static final Version NONE = new Version(null, null);
    }

    /** The texts by link. {@code failed} has the links that may work another time, but not those that do not exist. */
    public record Downloads(Map<String, String> bodies, Set<String> failed) {}

    private static final class StatusException extends IOException {
        private final int status;

        StatusException(int status) {
            super("HTTP " + status);
            this.status = status;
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

    private HttpFetcher() {}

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
        try (HttpClient http = newClient()) {
            return fetch(http, url, saved, parser);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            SkyblockEnhancements.LOGGER.warn("Interrupted fetching {}", url);
            return null;
        } catch (Exception e) {
            SkyblockEnhancements.LOGGER.warn("GET request to {} failed: {}", url, e.toString());
            return null;
        }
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
                            () -> fetch(http, url, Version.NONE, (reader, _) -> readAll(reader)).value())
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

    private static <T> StreamResult<T> fetch(HttpClient http, String url, Version saved, StreamParser<T> parser)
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
                throw new StatusException(status);
            }
            Version version = new Version(
                    response.headers().firstValue("ETag").orElse(null),
                    response.headers().firstValue("Last-Modified").orElse(null));
            boolean gzip = response.headers()
                    .firstValue("Content-Encoding")
                    .filter("gzip"::equalsIgnoreCase)
                    .isPresent();
            try (InputStream decoded = gzip ? new GZIPInputStream(raw, 16_384) : raw;
                    Reader reader = new BufferedReader(
                            new InputStreamReader(decoded, StandardCharsets.UTF_8), 16_384)) {
                return new StreamResult<>(parser.parse(reader, version), version, false);
            }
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
