package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceSource.Snapshot;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Version;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

/** A list on disk, for the ones that rarely change. {@code T} is what it has for each name. */
final class PriceFile<T> implements PriceSource.Store<Map<String, T>> {

    private static final Gson GSON = new Gson();

    private record Saved<T>(String etag, String lastModified, long checkedAt, Map<String, T> values) {}

    private final Path file;
    private final Type savedType;

    PriceFile(Path file, Class<T> valueType) {
        this.file = file;
        this.savedType = TypeToken.getParameterized(Saved.class, valueType).getType();
    }

    @Override
    public Snapshot<Map<String, T>> read() {
        if (!Files.exists(file)) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            Saved<T> saved = GSON.fromJson(reader, savedType);
            if (saved == null || saved.values() == null || saved.values().isEmpty()
                    || saved.values().values().stream().anyMatch(Objects::isNull)) {
                return null;
            }
            return new Snapshot<>(
                    saved.values(), new Version(saved.etag(), saved.lastModified()), saved.checkedAt());
        } catch (IOException | RuntimeException e) { // Gson throws many kinds for a damaged file.
            SkyblockEnhancements.LOGGER.warn("Could not read {}", file.getFileName(), e);
            return null;
        }
    }

    @Override
    public void write(Snapshot<Map<String, T>> snapshot) {
        Version version = snapshot.version();
        try {
            AtomicFiles.writeJson(
                    file,
                    new Saved<>(version.etag(), version.lastModified(), snapshot.checkedAt(), snapshot.value()),
                    GSON);
        } catch (IOException | JsonParseException e) {
            SkyblockEnhancements.LOGGER.warn("Could not save {}", file.getFileName(), e);
        }
    }
}
