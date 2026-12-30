package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode.Problem;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode.ShareCodeException;
import com.google.gson.JsonParseException;

/** The code for sharing a {@link PriceStyle}. The burgers stay out of it, as they are the player's own progress. */
public final class PriceStyleCode {

    static final int MAX_LENGTH = 100_000;

    private static final String PREFIX = "SBEPRICE:";

    /** {@code style} is null if there is a {@code problem}, which is null otherwise. */
    public record Result(PriceStyle style, Problem problem) {}

    private PriceStyleCode() {}

    public static String of(PriceStyle style) {
        // Through a tree, which leaves out the line breaks of the saved file.
        return ShareCode.pack(PREFIX, AtomicFiles.prettyGson().toJsonTree(style.withBurgers(0)).toString());
    }

    /** Reads the first code in a text. The style gets the burgers of {@code current}. */
    public static Result read(String text, PriceStyle current) {
        try {
            String json = ShareCode.unpackFirst(PREFIX, text, MAX_LENGTH);
            PriceStyle style = AtomicFiles.prettyGson().fromJson(json, PriceStyle.class);
            if (style != null) {
                return new Result(style.withBurgers(current.burgers()), null);
            }
        } catch (ShareCodeException e) {
            return new Result(null, e.problem());
        } catch (JsonParseException | IllegalStateException e) {
            // Not a style. Falls through.
        }
        return new Result(null, Problem.UNREADABLE);
    }
}
