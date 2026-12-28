package com.github.kd_gaming1.skyblockenhancements.util;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

/** Makes player heads with a custom texture, which most SkyBlock items without a model of their own are. */
public final class PlayerHeads {

    private PlayerHeads() {}

    /** {@code textureBase64} is what heads have as their texture property. Without one it is a normal head. */
    public static ItemStack of(String textureBase64) {
        ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
        if (textureBase64 != null && !textureBase64.isBlank()) {
            String trimmed = textureBase64.trim();
            UUID uuid = UUID.nameUUIDFromBytes(trimmed.getBytes(StandardCharsets.UTF_8));
            PropertyMap properties = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", trimmed)));
            GameProfile profile = new GameProfile(uuid, "sbe_icon", properties);
            stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
        }
        return stack;
    }
}
