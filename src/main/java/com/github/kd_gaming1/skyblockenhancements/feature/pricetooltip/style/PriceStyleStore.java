package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.JsonFile;
import java.nio.file.Path;

/** Keeps the {@link PriceStyle} in a file, which is first read when a style is needed. */
public final class PriceStyleStore {

    private final Path path;
    private final JsonFile<PriceStyle> file;
    /** Called on the writer thread. */
    private final Runnable onSaveFailed;
    private PriceStyle style;

    public PriceStyleStore(Path path, Runnable onSaveFailed) {
        this.path = path;
        this.file = new JsonFile<>(path, AtomicFiles.prettyGson(), PriceStyle.class);
        this.onSaveFailed = onSaveFailed;
    }

    public PriceStyle get() {
        if (style == null) {
            PriceStyle saved = file.readOrNull();
            style = saved != null ? saved : PriceStyle.DEFAULT;
        }
        return style;
    }

    /** Uses the style right away and saves it in the background. */
    public void save(PriceStyle changed) {
        get();
        style = changed;
        if (!file.canWrite()) {
            onSaveFailed.run();
            return;
        }
        AtomicFiles.writeStringAsync(path, AtomicFiles.prettyGson().toJson(changed), e -> {
            SkyblockEnhancements.LOGGER.error("Could not save the look of the price tooltips", e);
            onSaveFailed.run();
        });
    }
}
