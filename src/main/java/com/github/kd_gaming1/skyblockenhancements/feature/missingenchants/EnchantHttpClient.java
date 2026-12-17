package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** Thin {@link HttpClient} wrapper for fetching NEU enchantment data off the client thread. */
final class EnchantHttpClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String USER_AGENT = "SkyblockEnhancements";

    private final HttpClient http;

    EnchantHttpClient(HttpClient http) {
        this.http = http;
    }

    /**
     * Performs a conditional GET request using {@code If-None-Match} when {@code etag} is present.
     * Returns {@link FetchResult#NOT_MODIFIED} on HTTP 304, a body+ETag result on HTTP 2xx, or
     * {@code null} on failure.
     */
    FetchResult getIfChanged(String url, String etag) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", USER_AGENT)
                    .timeout(TIMEOUT)
                    .GET();
            if (etag != null && !etag.isBlank()) {
                builder.header("If-None-Match", etag);
            }

            HttpResponse<String> response =
                    http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            if (status == 304) {
                return FetchResult.NOT_MODIFIED;
            }
            if (status < 200 || status >= 300) {
                SkyblockEnhancements.LOGGER.warn("HTTP {} fetching {}", status, url);
                return null;
            }
            String responseEtag = response.headers().firstValue("ETag").orElse(null);
            return new FetchResult(response.body(), responseEtag, false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            SkyblockEnhancements.LOGGER.warn("Interrupted fetching {}", url);
            return null;
        } catch (Exception e) {
            SkyblockEnhancements.LOGGER.warn("GET request to {} failed: {}", url, e.getMessage());
            return null;
        }
    }

    record FetchResult(String body, String etag, boolean notModified) {
        static final FetchResult NOT_MODIFIED = new FetchResult(null, null, true);
    }
}
