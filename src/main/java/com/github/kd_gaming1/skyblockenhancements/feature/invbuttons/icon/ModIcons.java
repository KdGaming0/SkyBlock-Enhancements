package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.util.GuiTextures;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

/** Icons of installed mods, loaded when first drawn. Call {@link #close()} when they are no longer shown. */
public final class ModIcons {

    private static final int WANTED_SIZE = 32;

    private final Map<String, Optional<Identifier>> icons = new HashMap<>();

    /** Null if the mod has no usable icon. */
    public Identifier get(String modId) {
        return icons.computeIfAbsent(modId, ModIcons::load).orElse(null);
    }

    private static Optional<Identifier> load(String modId) {
        Path path = FabricLoader.getInstance().getModContainer(modId)
                .flatMap(mod -> mod.getMetadata().getIconPath(WANTED_SIZE).flatMap(mod::findPath))
                .orElse(null);
        if (path == null) {
            return Optional.empty();
        }
        try (InputStream in = Files.newInputStream(path)) {
            Identifier id = Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "mod_icon/" + modId);
            GuiTextures.register(id, NativeImage.read(in));
            return Optional.of(id);
        } catch (IOException | RuntimeException e) {
            SkyblockEnhancements.LOGGER.debug("Could not load the icon of {}", modId, e);
            return Optional.empty();
        }
    }

    public void close() {
        icons.values().stream().flatMap(Optional::stream).forEach(GuiTextures::release);
        icons.clear();
    }
}
