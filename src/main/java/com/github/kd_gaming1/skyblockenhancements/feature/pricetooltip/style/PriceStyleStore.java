package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.JsonFile;
import java.nio.file.Path;

/** Keeps the {@link PriceStyle} in a file, which is first read when a style is needed. */
public final class PriceStyleStore {

    private final Path path;
    /** Lazily created so {@link AtomicFiles#prettyGson()} is never initialized while price tooltips are off. */
    private JsonFile<PriceStyle> file;
    /** Called on the writer thread. */
    private final Runnable onSaveFailed;
    private PriceStyle style;

    public PriceStyleStore(Path path, Runnable onSaveFailed) {
        this.path = path;
        this.onSaveFailed = onSaveFailed;
    }

    private JsonFile<PriceStyle> file() {
        if (file == null) {
            file = new JsonFile<>(path, AtomicFiles.prettyGson(), PriceStyle.class);
        }
        return file;
    }

    public PriceStyle get() {
        if (style == null) {
            PriceStyle saved = file().readOrNull();
            style = saved != null ? saved : PriceStyle.DEFAULT;
        }
        return style;
    }

    /** Uses the style right away and saves it in the background. */
    public void save(PriceStyle changed) {
        get();
        style = changed;
        if (!file().canWrite()) {
            onSaveFailed.run();
            return;
        }
        AtomicFiles.writeStringAsync(path, AtomicFiles.prettyGson().toJson(changed), e -> {
            SkyblockEnhancements.LOGGER.error("Could not save the look of the price tooltips", e);
            onSaveFailed.run();
        });
    }
}
