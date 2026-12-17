package com.github.kd_gaming1.skyblockenhancements.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Unified SkyBlock item & lore inspector shared across features (Slot Binding rarity colors,
 * Rarity Drop Guard, Potion Effect Overlay, Missing Enchantments).
 */
public final class SkyblockItemUtil {

    private SkyblockItemUtil() {}

    /** Resolves an item's SkyBlock rarity by scanning its lore bottom-up. */
    public static Optional<ItemRarity> getRarity(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null) {
            return Optional.empty();
        }
        List<Component> lines = lore.lines();
        for (int i = lines.size() - 1; i >= 0; i--) {
            String stripped = TextUtil.stripColorCodes(lines.get(i).getString()).trim();
            Optional<ItemRarity> rarity = ItemRarity.fromStrippedLine(stripped);
            if (rarity.isPresent()) {
                return rarity;
            }
        }
        return Optional.empty();
    }

    /** Resolves both the rarity and trailing item-type suffix (e.g. {@code "SWORD"}) from lore. */
    public static Optional<ItemRarity.RarityLine> getRarityLine(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null) {
            return Optional.empty();
        }
        List<Component> lines = lore.lines();
        for (int i = lines.size() - 1; i >= 0; i--) {
            String stripped = TextUtil.stripColorCodes(lines.get(i).getString()).trim();
            Optional<ItemRarity.RarityLine> parsed = ItemRarity.parseRarityLine(stripped);
            if (parsed.isPresent()) {
                return parsed;
            }
        }
        return Optional.empty();
    }

    /** Returns all lore lines with {@code §}-codes stripped, or an empty list if none. */
    public static List<String> getStrippedLoreLines(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Collections.emptyList();
        }
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null || lore.lines().isEmpty()) {
            return Collections.emptyList();
        }
        List<Component> raw = lore.lines();
        List<String> result = new ArrayList<>(raw.size());
        for (Component line : raw) {
            result.add(TextUtil.stripColorCodes(line.getString()));
        }
        return result;
    }

    /** Returns the item's SkyBlock {@code ExtraAttributes} compound (or root custom data). */
    public static Optional<CompoundTag> getExtraAttributes(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null || customData.isEmpty()) {
            return Optional.empty();
        }
        CompoundTag tag = customData.copyTag();
        if (tag.contains("ExtraAttributes")) {
            return tag.getCompound("ExtraAttributes");
        }
        return Optional.of(tag);
    }

    /** Returns the Hypixel SkyBlock item UUID ({@code ExtraAttributes.uuid}), if present. */
    public static Optional<String> getSkyblockUuid(ItemStack stack) {
        return getExtraAttributes(stack)
                .flatMap(tag -> tag.getString("uuid"))
                .filter(s -> !s.isBlank());
    }

    /** Returns the Hypixel SkyBlock internal item ID ({@code ExtraAttributes.id}), if present. */
    public static Optional<String> getSkyblockId(ItemStack stack) {
        return getExtraAttributes(stack)
                .flatMap(tag -> tag.getString("id"))
                .filter(s -> !s.isBlank());
    }

    /** Returns the item's SkyBlock enchantments map ({@code id -> level}), or an empty map. */
    public static Map<String, Integer> getEnchantments(ItemStack stack) {
        Optional<CompoundTag> enchantsOpt = getExtraAttributes(stack)
                .flatMap(tag -> tag.getCompound("enchantments"));
        if (enchantsOpt.isEmpty()) {
            return Collections.emptyMap();
        }
        CompoundTag enchants = enchantsOpt.get();
        Map<String, Integer> result = new HashMap<>(enchants.size());
        for (String key : enchants.keySet()) {
            enchants.getInt(key).ifPresent(level -> result.put(key, level));
        }
        return result;
    }
}
