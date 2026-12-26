package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.zip.GZIPInputStream;

/** Downloads text, and can skip it if nothing changed. Blocks, so never call it on the client thread. */
public final class HttpFetcher {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String USER_AGENT = "SkyblockEnhancements";

    /** What identifies the version that is already saved. Either can be null. */
    public record Version(String etag, String lastModified) {
        public static final Version NONE = new Version(null, null);
    }

    public record FetchResult(String body, Version version, boolean notModified) {
        public static final FetchResult NOT_MODIFIED = new FetchResult(null, Version.NONE, true);

        public FetchResult(String body, Version version) {
            this(body, version, false);
        }
    }

    private HttpFetcher() {}

    /** Returns {@link FetchResult#NOT_MODIFIED} if {@code saved} is still current, or null on failure. */
    public static FetchResult getIfChanged(String url, Version saved) {
        try (HttpClient http = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(CONNECT_TIMEOUT)
                .build()) {
            HttpRequest.Builder request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", USER_AGENT)
                    .header("Accept-Encoding", "gzip")
                    .timeout(TIMEOUT)
                    .GET();
            addIfPresent(request, "If-None-Match", saved.etag());
            addIfPresent(request, "If-Modified-Since", saved.lastModified());

            HttpResponse<byte[]> response = http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
            int status = response.statusCode();
            if (status == 304) {
                return FetchResult.NOT_MODIFIED;
            }
            if (status < 200 || status >= 300) {
                SkyblockEnhancements.LOGGER.warn("HTTP {} fetching {}", status, url);
                return null;
            }
            Version version = new Version(
                    response.headers().firstValue("ETag").orElse(null),
                    response.headers().firstValue("Last-Modified").orElse(null));
            return new FetchResult(decode(response), version);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            SkyblockEnhancements.LOGGER.warn("Interrupted fetching {}", url);
            return null;
        } catch (Exception e) {
            SkyblockEnhancements.LOGGER.warn("GET request to {} failed: {}", url, e.toString());
            return null;
        }
    }

    private static void addIfPresent(HttpRequest.Builder request, String header, String value) {
        if (value != null && !value.isBlank()) {
            request.header(header, value);
        }
    }

    /** Java's client does not unpack responses itself. */
    private static String decode(HttpResponse<byte[]> response) throws IOException {
        byte[] body = response.body();
        if (response.headers().firstValue("Content-Encoding").filter("gzip"::equalsIgnoreCase).isPresent()) {
            try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(body))) {
                body = in.readAllBytes();
            }
        }
        return new String(body, StandardCharsets.UTF_8);
    }
}
