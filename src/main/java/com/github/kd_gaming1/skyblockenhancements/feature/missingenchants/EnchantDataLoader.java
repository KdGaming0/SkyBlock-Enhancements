package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Loads cached enchantment data from disk first, then asynchronously refreshes from the NEU
 * repository and atomically updates the cache. Never blocks the client/tooltip thread.
 */
final class EnchantDataLoader {

    private static final String NEU_ENCHANTS_URL =
            "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/constants/enchants.json";

    private static final AtomicBoolean LOAD_STARTED = new AtomicBoolean(false);
    private static Path registeredPath;
    private static Consumer<EnchantCatalog> registeredPublish;

    private final Path cachePath;
    private final Path etagPath;
    private final java.util.function.Function<String, EnchantHttpClient.FetchResult> fetch;
    private final Consumer<EnchantCatalog> publish;

    EnchantDataLoader(Path cachePath, Supplier<String> download, Consumer<EnchantCatalog> publish) {
        this(
                cachePath,
                etag -> {
                    String body = download.get();
                    return body == null ? null : new EnchantHttpClient.FetchResult(body, null, false);
                },
                publish);
    }

    EnchantDataLoader(
            Path cachePath,
            java.util.function.Function<String, EnchantHttpClient.FetchResult> fetch,
            Consumer<EnchantCatalog> publish) {
        this.cachePath = cachePath;
        this.etagPath = cachePath.resolveSibling(cachePath.getFileName() + ".etag");
        this.fetch = fetch;
        this.publish = publish;
    }

    static void register(Consumer<EnchantCatalog> publish) {
        registeredPath = FabricLoader.getInstance()
                .getConfigDir()
                .resolve(SkyblockEnhancements.MOD_ID)
                .resolve("data/constants/enchants.json");
        registeredPublish = publish;

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            if (isFeatureEnabled()) {
                startAsyncLoad(client);
            }
        });
    }

    /** Triggers the one-time background catalog load if the feature was enabled after startup. */
    static void ensureStarted() {
        if (LOAD_STARTED.get() || registeredPath == null || registeredPublish == null) {
            return;
        }
        startAsyncLoad(Minecraft.getInstance());
    }

    private static boolean isFeatureEnabled() {
        return SkyblockEnhancementsConfig.modEnabled
                && (SkyblockEnhancementsConfig.showMissingEnchantments
                        || SkyblockEnhancementsConfig.showNotMaxedEnchantments);
    }

    private static void startAsyncLoad(Minecraft client) {
        if (!LOAD_STARTED.compareAndSet(false, true)) {
            return;
        }
        Path path = registeredPath;
        Consumer<EnchantCatalog> publish = registeredPublish;
        CompletableFuture.runAsync(() -> {
            try (HttpClient http = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(15))
                    .build()) {
                EnchantHttpClient network = new EnchantHttpClient(http);
                new EnchantDataLoader(
                        path,
                        etag -> network.getIfChanged(NEU_ENCHANTS_URL, etag),
                        catalog -> client.execute(() -> publish.accept(catalog))
                ).load();
            }
        });
    }

    void load() {
        String cachedJson = null;
        try {
            if (Files.exists(cachePath)) {
                String diskJson = Files.readString(cachePath);
                publish.accept(EnchantCatalog.parse(diskJson));
                cachedJson = diskJson;
            }
        } catch (Exception e) {
            SkyblockEnhancements.LOGGER.warn("Failed to load cached enchant data", e);
        }

        String cachedEtag = cachedJson != null ? readEtag() : null;
        try {
            EnchantHttpClient.FetchResult result = fetch.apply(cachedEtag);
            if (result == null || result.notModified()) {
                return;
            }
            String json = result.body();
            if (json == null) {
                return;
            }
            if (json.equals(cachedJson)) {
                writeEtag(result.etag());
                return;
            }
            EnchantCatalog catalog = EnchantCatalog.parse(json);
            // Validate before writing so a corrupt response never overwrites a usable disk cache.
            try {
                AtomicFiles.writeString(cachePath, json);
                writeEtag(result.etag());
            } catch (Exception e) {
                SkyblockEnhancements.LOGGER.warn(
                        "Failed to save enchant data; using downloaded snapshot for this session", e);
            }
            publish.accept(catalog);
        } catch (Exception e) {
            SkyblockEnhancements.LOGGER.warn(
                    "Failed to refresh enchant data; retaining previous snapshot", e);
        }
    }

    private String readEtag() {
        try {
            if (Files.exists(etagPath)) {
                String etag = Files.readString(etagPath).strip();
                return etag.isEmpty() ? null : etag;
            }
        } catch (Exception ignored) {
            // Fall back to unconditional GET if ETag file is unreadable.
        }
        return null;
    }

    private void writeEtag(String etag) {
        if (etag == null || etag.isBlank()) {
            return;
        }
        try {
            AtomicFiles.writeString(etagPath, etag);
        } catch (Exception ignored) {
            // Non-critical optimization metadata.
        }
    }
}
