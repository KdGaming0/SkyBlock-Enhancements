package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.ui.UiGraphic;
import com.github.kd_gaming1.skyblockenhancements.util.GuiTextures;
import com.github.kd_gaming1.skyblockenhancements.util.ImageScaler;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

/** Textures of the user's own icons, loaded when first drawn. */
public final class CustomIcons {

    /** Enough for a 16 pixel icon at GUI Scale 4. */
    private static final int TEXTURE_SIDE = 64;

    private record Loaded(Identifier texture, UiGraphic graphic) {}

    private static final Map<String, Optional<Loaded>> LOADED = new HashMap<>();
    private static CustomIconFolder folder;
    private static int nextId;

    private CustomIcons() {}

    public static CustomIconFolder folder() {
        if (folder == null) {
            folder = new CustomIconFolder(FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve(SkyblockEnhancements.MOD_ID)
                    .resolve("icons"));
        }
        return folder;
    }

    /** Null if the file is missing or cannot be used. */
    public static UiGraphic get(String fileName) {
        return LOADED.computeIfAbsent(fileName, CustomIcons::load).map(Loaded::graphic).orElse(null);
    }

    public static boolean canDecode(byte[] png) {
        try (NativeImage _ = NativeImage.read(png)) {
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** Frees all textures. Those still in use load again, with any changes to their files. */
    public static void release() {
        LOADED.values().forEach(loaded -> loaded.ifPresent(icon -> GuiTextures.release(icon.texture())));
        LOADED.clear();
        ButtonIcons.clearCache();
    }

    private static Optional<Loaded> load(String fileName) {
        byte[] png = folder().read(fileName);
        if (png == null) {
            return Optional.empty();
        }
        try {
            NativeImage image = shrink(NativeImage.read(png));
            Identifier id = Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "custom_icon/" + nextId++);
            UiGraphic graphic = UiGraphic.of(id, image.getWidth(), image.getHeight());
            GuiTextures.register(id, image);
            return Optional.of(new Loaded(id, graphic));
        } catch (IOException | RuntimeException e) {
            SkyblockEnhancements.LOGGER.warn("Could not load the icon {}", fileName, e);
            return Optional.empty();
        }
    }

    private static NativeImage shrink(NativeImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        int longest = Math.max(width, height);
        if (longest <= TEXTURE_SIDE) {
            return image;
        }
        int newWidth = Math.max(1, width * TEXTURE_SIDE / longest);
        int newHeight = Math.max(1, height * TEXTURE_SIDE / longest);
        try (image) {
            int[] pixels = ImageScaler.shrink(image.getPixels(), width, height, newWidth, newHeight);
            NativeImage result = new NativeImage(newWidth, newHeight, false);
            for (int y = 0; y < newHeight; y++) {
                int row = y * newWidth;
                for (int x = 0; x < newWidth; x++) {
                    result.setPixel(x, y, pixels[row + x]);
                }
            }
            return result;
        }
    }
}
