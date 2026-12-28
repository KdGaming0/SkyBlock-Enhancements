package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode.ShareCodeException;
import com.google.gson.JsonParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The code for sharing a {@link PriceStyle}. The burgers stay out of it, as they are the player's own progress. */
public final class PriceStyleCode {

    static final int MAX_LENGTH = 100_000;

    private static final String PREFIX = "SBEPRICE:";
    /** A code anywhere in a message. Without a version or content it is still found, to say that it is broken. */
    private static final Pattern CODE = Pattern.compile(PREFIX + "(?:v\\d++:)?+[A-Za-z0-9+/]*+={0,2}");

    public enum Problem {
        NO_CODE,
        UNREADABLE,
        NEWER_VERSION,
        TOO_LARGE
    }

    /** {@code style} is null if there is a {@code problem}, which is null otherwise. */
    public record Result(PriceStyle style, Problem problem) {}

    private PriceStyleCode() {}

    public static String of(PriceStyle style) {
        // Through a tree, which leaves out the line breaks of the saved file.
        return ShareCode.pack(PREFIX, AtomicFiles.prettyGson().toJsonTree(style.withBurgers(0)).toString());
    }

    /** Reads the first code in a text. The style gets the burgers of {@code current}. */
    public static Result read(String text, PriceStyle current) {
        Matcher matcher = CODE.matcher(text != null ? text : "");
        if (!matcher.find()) {
            return new Result(null, Problem.NO_CODE);
        }
        try {
            String json = ShareCode.unpack(PREFIX, matcher.group(), MAX_LENGTH);
            PriceStyle style = AtomicFiles.prettyGson().fromJson(json, PriceStyle.class);
            if (style != null) {
                return new Result(style.withBurgers(current.burgers()), null);
            }
        } catch (ShareCodeException e) {
            return new Result(null, switch (e.problem()) {
                case UNREADABLE -> Problem.UNREADABLE;
                case NEWER_VERSION -> Problem.NEWER_VERSION;
                case TOO_LARGE -> Problem.TOO_LARGE;
            });
        } catch (JsonParseException | IllegalStateException e) {
            // Not a style. Falls through.
        }
        return new Result(null, Problem.UNREADABLE);
    }
}
