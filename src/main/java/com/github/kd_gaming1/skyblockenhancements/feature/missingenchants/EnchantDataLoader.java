package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Loads cached enchantment data from disk first, then asynchronously refreshes from the NEU
 * repository and atomically updates the cache. Never blocks the client/tooltip thread.
 */
final class EnchantDataLoader {

    private static final String NEU_ENCHANTS_URL =
            "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/constants/enchants.json";

    private final Path cachePath;
    private final Supplier<String> download;
    private final Consumer<EnchantCatalog> publish;

    EnchantDataLoader(Path cachePath, Supplier<String> download, Consumer<EnchantCatalog> publish) {
        this.cachePath = cachePath;
        this.download = download;
        this.publish = publish;
    }

    static void register(Consumer<EnchantCatalog> publish) {
        Path path = FabricLoader.getInstance()
                .getConfigDir()
                .resolve(SkyblockEnhancements.MOD_ID)
                .resolve("data/constants/enchants.json");

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> CompletableFuture.runAsync(() -> {
            try (HttpClient http = HttpClient.newHttpClient()) {
                EnchantHttpClient network = new EnchantHttpClient(http);
                new EnchantDataLoader(
                        path,
                        () -> network.getString(NEU_ENCHANTS_URL),
                        catalog -> client.execute(() -> publish.accept(catalog))
                ).load();
            }
        }));
    }

    void load() {
        try {
            if (Files.exists(cachePath)) {
                publish.accept(EnchantCatalog.parse(Files.readString(cachePath)));
            }
        } catch (Exception e) {
            SkyblockEnhancements.LOGGER.warn("Failed to load cached enchant data", e);
        }

        try {
            String json = download.get();
            if (json == null) {
                return;
            }
            EnchantCatalog catalog = EnchantCatalog.parse(json);
            // Validate before writing so a corrupt response never overwrites a usable disk cache.
            try {
                AtomicFiles.writeString(cachePath, json);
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
}
