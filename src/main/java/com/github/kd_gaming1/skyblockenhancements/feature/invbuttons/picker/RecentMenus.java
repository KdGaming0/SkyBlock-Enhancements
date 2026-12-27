package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MenuTitle;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.util.GuiContext;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** Titles of the menus opened lately, to choose from in {@link MenuPickerScreen}. Kept in a local file. */
public final class RecentMenus {

    public static final String FILE_NAME = "recent_menus.json";
    public static final int MAX = 30;

    private static Path savedFile;
    private static boolean loaded;
    private static RecentMenus instance = new RecentMenus();

    /** The last full title for each one without its page number, oldest first. */
    private final Map<String, String> titles = new LinkedHashMap<>();
    private String newestKey;

    public static void init(Path file) {
        savedFile = file;
        loaded = false;
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!InventoryButtons.isEnabled()
                    || screen instanceof InventoryScreen
                    || screen instanceof CreativeModeInventoryScreen) {
                return;
            }
            String title = GuiContext.getTitleOrNull(screen);
            if (title != null) {
                ensureLoaded();
                // Reordering alone is not worth writing to disk every time a menu opens.
                if (instance.add(title)) {
                    AtomicFiles.writeStringAsync(file, instance.toJson());
                }
            }
        });
    }

    private static void ensureLoaded() {
        if (!loaded && savedFile != null) {
            loaded = true;
            instance = load(savedFile);
        }
    }

    static List<String> recent() {
        ensureLoaded();
        return instance.newestFirst();
    }

    public static RecentMenus load(Path file) {
        RecentMenus menus = new RecentMenus();
        if (!Files.exists(file)) {
            return menus;
        }
        try {
            String[] saved = AtomicFiles.prettyGson().fromJson(
                    Files.readString(file, StandardCharsets.UTF_8), String[].class);
            for (String title : saved != null ? saved : new String[0]) {
                if (title != null) {
                    menus.add(title);
                }
            }
        } catch (IOException | JsonParseException e) {
            SkyblockEnhancements.LOGGER.warn("Failed to read recently opened menus from {}", file, e);
        }
        return menus;
    }

    /** Returns whether this menu was not in the list yet. */
    public boolean add(String title) {
        String name = MenuTitle.withoutPage(title);
        if (name.isEmpty()) {
            return false;
        }
        if (name.equals(newestKey)) {
            titles.put(name, title);
            return false;
        }
        boolean added = titles.remove(name) == null;
        titles.put(name, title);
        newestKey = name;
        if (titles.size() > MAX) {
            titles.remove(titles.keySet().iterator().next());
        }
        return added;
    }

    public List<String> newestFirst() {
        return new ArrayList<>(titles.values()).reversed();
    }

    public String toJson() {
        return AtomicFiles.prettyGson().toJson(titles.values());
    }
}
