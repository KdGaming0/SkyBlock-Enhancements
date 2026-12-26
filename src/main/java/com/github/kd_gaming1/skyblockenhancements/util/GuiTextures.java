package com.github.kd_gaming1.skyblockenhancements.util;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
//? if >=26.4 {
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
//?} else {
/*import net.minecraft.client.renderer.texture.DynamicTexture;
*///?}
import net.minecraft.resources.Identifier;

/** Textures made from images that are not in a resource pack. They stay when resource packs reload. */
public final class GuiTextures {

    private GuiTextures() {}

    /** Takes over the image, so do not use or close it afterwards. */
    public static void register(Identifier id, NativeImage image) {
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

    public static void release(Identifier id) {
        Minecraft.getInstance().getTextureManager().release(id);
    }
}
