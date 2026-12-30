package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.JsonFile;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * All slot layouts, in a file that is first read when they are needed. They are the same on every SkyBlock profile,
 * like the buttons that switch between them. Only the default one is not: just its place in the list is here, and what
 * is in it is in the {@link SlotStore} of each profile. It cannot be renamed.
 */
public final class SlotLayoutList {

    static final String FILE_NAME = "slot_layouts.json";
    /** Stands for the layout after the current one, wherever an id can be used. */
    public static final String NEXT = "next";

    private static final int VERSION = 1;
    private static final SlotLayout DEFAULT = new SlotLayout(SlotLayout.DEFAULT_ID, "Default", LayoutSlots.EMPTY);

    private final Path path;
    private JsonFile<JsonObject> file;
    private List<SlotLayout> layouts;

    public SlotLayoutList(Path path) {
        this.path = path;
    }

    public static String newId() {
        return "layout_" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Always has the default layout, which is empty here. */
    public List<SlotLayout> all() {
        if (layouts == null) {
            file = JsonFile.playerData(
                    path, AtomicFiles.prettyGson(), JsonObject.class, "skyblock_enhancements.file.slot_layouts");
            JsonObject root = file.readOrNull();
            layouts = read(root != null ? root.get("layouts") : null);
        }
        return layouts;
    }

    /** Whether changes are lost when the game closes, to keep what is in the file. */
    public boolean isReadOnly() {
        all();
        return file.isReadOnly();
    }

    /** Null if there is no such layout. */
    public SlotLayout findById(String id) {
        return all().stream().filter(layout -> layout.id().equals(id)).findFirst().orElse(null);
    }

    /** For names typed by the player. Null if there is no such layout. */
    public SlotLayout findByName(String name) {
        String wanted = name.strip();
        return all().stream().filter(layout -> layout.name().equalsIgnoreCase(wanted)).findFirst().orElse(null);
    }

    /** The layout to switch to on this island. Null if there is none, or not on SkyBlock. */
    public SlotLayout forIsland(String island) {
        return island == null
                ? null
                : all().stream().filter(layout -> layout.islands().contains(island)).findFirst().orElse(null);
    }

    /** The one after {@code id}, and the first one after the last. */
    public SlotLayout after(String id) {
        return all().get((all().indexOf(findById(id)) + 1) % all().size());
    }

    /** Changes one layout. Does nothing if there is no such layout. */
    void saveSlots(String id, LayoutSlots slots) {
        save(all().stream().map(layout -> layout.id().equals(id) ? layout.withSlots(slots) : layout).toList());
    }

    /** Uses the layouts right away and saves them in the background. */
    public void save(List<SlotLayout> changed) {
        List<SlotLayout> usable = usable(changed);
        if (all().equals(usable)) {
            return;
        }
        layouts = usable;
        file.save(write(usable));
    }

    private static List<SlotLayout> usable(List<SlotLayout> found) {
        List<SlotLayout> result = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (SlotLayout layout : found) {
            if (layout.id().isBlank() || layout.id().equals(NEXT) || !ids.add(layout.id())) {
                continue;
            }
            if (layout.isDefault()) {
                result.add(DEFAULT);
            } else {
                result.add(layout.name().isBlank() ? layout.withName(layout.id()) : layout);
            }
        }
        if (!ids.contains(SlotLayout.DEFAULT_ID)) {
            result.addFirst(DEFAULT);
        }
        return List.copyOf(result);
    }

    // ── File ────────────────────────────────────────────────────────────────────

    private static JsonObject write(List<SlotLayout> layouts) {
        JsonArray layoutsArr = new JsonArray();
        for (SlotLayout layout : layouts) {
            JsonObject layoutObj = new JsonObject();
            layoutObj.addProperty("id", layout.id());
            layoutObj.addProperty("name", layout.name());
            if (!layout.isDefault()) {
                SlotJson.writeContent(layoutObj, layout);
                SlotJson.writeUnused(layoutObj, layout);
            }
            layoutsArr.add(layoutObj);
        }
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        root.add("layouts", layoutsArr);
        return root;
    }

    private static List<SlotLayout> read(JsonElement element) {
        List<SlotLayout> found = new ArrayList<>();
        if (element instanceof JsonArray layoutsArr) {
            for (JsonElement el : layoutsArr) {
                if (el instanceof JsonObject layoutObj) {
                    found.add(SlotJson.readLayout(layoutObj, SlotJson.readString(layoutObj.get("id"))));
                }
            }
        }
        return usable(found);
    }
}
