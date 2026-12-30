package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode.Problem;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode.ShareCodeException;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

/** The code for sharing a {@link SlotLayout}. It has no locks if the layout uses those of the SkyBlock profile. */
public final class SlotLayoutCode {

    static final int MAX_LENGTH = 20_000;

    private static final String PREFIX = "SBESLOT:";

    /** {@code layout} is null if there is a {@code problem}, which is null otherwise. */
    public record Result(SlotLayout layout, Problem problem) {}

    private SlotLayoutCode() {}

    public static String of(SlotLayout layout) {
        JsonObject root = new JsonObject();
        root.addProperty("name", layout.name());
        SlotJson.writeContent(root, layout);
        return ShareCode.pack(PREFIX, root.toString());
    }

    /** Reads the first code in a text. The layout has a new id, and a name that another player chose. */
    public static Result read(String text) {
        try {
            String json = ShareCode.unpackFirst(PREFIX, text, MAX_LENGTH);
            JsonObject root = AtomicFiles.prettyGson().fromJson(json, JsonObject.class);
            if (root != null && root.has("binds")) {
                return new Result(SlotJson.readLayout(root, SlotLayoutList.newId()), null);
            }
        } catch (ShareCodeException e) {
            return new Result(null, e.problem());
        } catch (JsonParseException | IllegalStateException | NumberFormatException e) {
            // Not a layout. Falls through.
        }
        return new Result(null, Problem.UNREADABLE);
    }
}
