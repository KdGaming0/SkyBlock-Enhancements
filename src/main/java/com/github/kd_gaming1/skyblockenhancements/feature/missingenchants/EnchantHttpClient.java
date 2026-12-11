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

    /** Performs a GET request and returns the UTF-8 response body, or {@code null} on failure. */
    String getString(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", USER_AGENT)
                    .timeout(TIMEOUT)
                    .GET()
                    .build();

            HttpResponse<String> response =
                    http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                SkyblockEnhancements.LOGGER.warn("HTTP {} fetching {}", response.statusCode(), url);
                return null;
            }
            return response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            SkyblockEnhancements.LOGGER.warn("Interrupted fetching {}", url);
            return null;
        } catch (Exception e) {
            SkyblockEnhancements.LOGGER.warn("GET request to {} failed: {}", url, e.getMessage());
            return null;
        }
    }
}
