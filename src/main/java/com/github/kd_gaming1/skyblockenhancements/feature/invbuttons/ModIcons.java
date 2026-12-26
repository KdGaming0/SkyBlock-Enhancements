package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
//? if >=26.4 {
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
//?} else {
/*import net.minecraft.client.renderer.texture.DynamicTexture;
*///?}
import net.minecraft.resources.Identifier;

/** Icons of installed mods, loaded when first drawn. Call {@link #close()} when they are no longer shown. */
final class ModIcons implements AutoCloseable {

    private static final int WANTED_SIZE = 32;

    private final Map<String, Optional<Identifier>> icons = new HashMap<>();

    /** Null if the mod has no usable icon. */
    Identifier get(String modId) {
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
            register(id, NativeImage.read(in));
            return Optional.of(id);
        } catch (IOException | RuntimeException e) {
            SkyblockEnhancements.LOGGER.debug("Could not load the icon of {}", modId, e);
            return Optional.empty();
        }
    }

    private static void register(Identifier id, NativeImage image) {
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        //? if >=26.4 {
        try (image) { // Only copied to the GPU here, while DynamicTexture on 26.3 keeps and closes it.
            textures.registerProvider(
                    id, new ExternalTextureProvider(TextureResources.from2dImage(id::toString, image)));
        }
        //?} else {
        /*textures.register(id, new DynamicTexture(id::toString, image));
        *///?}
    }

    @Override
    public void close() {
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        icons.values().stream().map(icon -> icon.orElse(null)).filter(Objects::nonNull).forEach(textures::release);
        icons.clear();
    }
}
