package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** How layouts are written in files and share codes. Reading leaves out malformed entries rather than failing. */
final class SlotJson {

    private static final String UNUSED_LOCKS = "unused_locked";
    private static final String UNUSED_ISLANDS = "unused_islands";

    private SlotJson() {}

    /** What is only kept for the player, and nobody else needs. */
    static void writeUnused(JsonObject layoutObj, SlotLayout layout) {
        writeIslands(layoutObj, UNUSED_ISLANDS, layout.unusedIslands());
        if (layout.slots().unusedLocks() != 0) {
            layoutObj.add(UNUSED_LOCKS, writeLocks(layout.slots().unusedLocks()));
        }
    }

    private static void writeIslands(JsonObject layoutObj, String key, List<String> islands) {
        if (!islands.isEmpty()) {
            JsonArray islandsArr = new JsonArray();
            islands.forEach(islandsArr::add);
            layoutObj.add(key, islandsArr);
        }
    }

    private static List<String> readIslands(JsonElement element) {
        List<String> islands = new ArrayList<>();
        if (element instanceof JsonArray islandsArr) {
            islandsArr.forEach(island -> islands.add(readString(island)));
            islands.removeIf(String::isBlank);
        }
        return islands;
    }

    /** Everything but the id, the name and {@link #writeUnused}. */
    static void writeContent(JsonObject layoutObj, SlotLayout layout) {
        writeIslands(layoutObj, "islands", layout.islands());
        if (layout.slots().ownLocks() != null) {
            layoutObj.add("locked", writeLocks(layout.slots().ownLocks()));
        }
        layoutObj.add("binds", writeBinds(layout.slots().binds()));
    }

    static SlotLayout readLayout(JsonObject layoutObj, String id) {
        Long ownLocks = layoutObj.has("locked") ? (Long) readLocks(layoutObj.get("locked")) : null;
        LayoutSlots slots = new LayoutSlots(
                readBinds(layoutObj.get("binds")), ownLocks, readLocks(layoutObj.get(UNUSED_LOCKS)));
        return new SlotLayout(
                id,
                readString(layoutObj.get("name")),
                slots,
                readIslands(layoutObj.get("islands")),
                readIslands(layoutObj.get(UNUSED_ISLANDS)));
    }

    static String readString(JsonElement element) {
        return element != null && element.isJsonPrimitive() ? element.getAsString() : "";
    }

    static JsonArray writeLocks(long locks) {
        JsonArray lockedArr = new JsonArray();
        for (int slot = 0; slot < 64; slot++) {
            if ((locks & (1L << slot)) != 0L) {
                lockedArr.add(slot);
            }
        }
        return lockedArr;
    }

    static long readLocks(JsonElement element) {
        long locks = 0L;
        if (element instanceof JsonArray lockedArr) {
            for (JsonElement el : lockedArr) {
                if (isNumber(el)) {
                    int slot = el.getAsInt();
                    if (slot >= 0 && slot < 64) {
                        locks |= 1L << slot;
                    }
                }
            }
        }
        return locks;
    }

    static JsonObject writeBinds(Map<Integer, Integer> binds) {
        JsonObject bindsObj = new JsonObject();
        binds.forEach((source, hotbar) -> bindsObj.addProperty(String.valueOf(source), hotbar));
        return bindsObj;
    }

    static Map<Integer, Integer> readBinds(JsonElement element) {
        Map<Integer, Integer> binds = new HashMap<>();
        if (element instanceof JsonObject bindsObj) {
            for (Map.Entry<String, JsonElement> entry : bindsObj.entrySet()) {
                if (!isNumber(entry.getValue())) {
                    continue;
                }
                try {
                    binds.put(Integer.parseInt(entry.getKey()), entry.getValue().getAsInt());
                } catch (NumberFormatException ignored) {
                    // Not a slot.
                }
            }
        }
        return binds;
    }

    private static boolean isNumber(JsonElement element) {
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber();
    }
}
