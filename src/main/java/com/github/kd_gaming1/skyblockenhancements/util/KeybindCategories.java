package com.github.kd_gaming1.skyblockenhancements.util;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/**
 * Shared keybind categories for SkyBlock Enhancements.
 */
public final class KeybindCategories {

    public static final KeyMapping.Category GENERAL = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "general"));

    private KeybindCategories() {}
}
