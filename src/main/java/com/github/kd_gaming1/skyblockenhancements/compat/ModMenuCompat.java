package com.github.kd_gaming1.skyblockenhancements.compat;

import com.terraformersmc.modmenu.ModMenu;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

/** The only class that uses Mod Menu, which is optional: check {@link #isLoaded()} before anything else. */
public final class ModMenuCompat {

    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("modmenu");

    private ModMenuCompat() {}

    public static boolean isLoaded() {
        return LOADED;
    }

    public static boolean hasConfigScreen(String modId) {
        return ModMenu.hasConfigScreen(modId);
    }

    /** May be null, and runs code of the other mod, which can fail in any way. */
    public static Screen createConfigScreen(String modId) {
        return ModMenu.getConfigScreen(modId, null);
    }

    public static Screen createModList() {
        return ModMenuApi.createModsScreen(null);
    }
}
