package com.github.kd_gaming1.skyblockenhancements.util;

import com.github.kd_gaming1.skyblockenhancements.mixin.util.CustomDataAccessor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/**
 * Unified SkyBlock item & lore inspector shared across features (Slot Binding rarity colors,
 * Rarity Drop Guard, Potion Effect Overlay, Missing Enchantments).
 */
public final class SkyblockItemUtil {

    private SkyblockItemUtil() {}

    /** Resolves an item's SkyBlock rarity by scanning its lore bottom-up, or {@code null} if none. */
    public static ItemRarity getRarityOrNull(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null) {
            return null;
        }
        List<Component> lines = lore.lines();
        for (int i = lines.size() - 1; i >= 0; i--) {
            String stripped = TextUtil.stripColorCodes(lines.get(i).getString());
            ItemRarity rarity = ItemRarity.fromStrippedLineOrNull(stripped);
            if (rarity != null) {
                return rarity;
            }
        }
        return null;
    }

    /** Resolves an item's SkyBlock rarity by scanning its lore bottom-up. */
    public static Optional<ItemRarity> getRarity(ItemStack stack) {
        return Optional.ofNullable(getRarityOrNull(stack));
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
            String stripped = TextUtil.stripColorCodes(lines.get(i).getString());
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
        for (int i = 0, size = raw.size(); i < size; i++) {
            result.add(TextUtil.stripColorCodes(raw.get(i).getString()));
        }
        return result;
    }

    /**
     * Returns a strictly read-only view of the item's SkyBlock {@code ExtraAttributes} compound
     * (or root custom data), avoiding deep-copying when {@link CustomDataAccessor} is applied.
     * Callers must never mutate the returned tag.
     */
    public static CompoundTag readExtraAttributesReadOnly(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null || customData.isEmpty()) {
            return null;
        }
        // In-game Mixin applies CustomDataAccessor for zero-copy reads; fall back in non-mixin tests.
        CompoundTag root = (Object) customData instanceof CustomDataAccessor accessor
                ? accessor.sbe$getTag()
                : customData.copyTag();
        Tag extra = root.get("ExtraAttributes");
        return extra instanceof CompoundTag compound ? compound : root;
    }

    /** Returns a safe copy of the item's SkyBlock {@code ExtraAttributes} compound (or root custom data). */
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

    /** Returns the Hypixel SkyBlock item UUID ({@code ExtraAttributes.uuid}), or {@code null}. */
    public static String getSkyblockUuidOrNull(ItemStack stack) {
        CompoundTag extra = readExtraAttributesReadOnly(stack);
        return readNonBlankString(extra, "uuid");
    }

    /** Returns the Hypixel SkyBlock item UUID ({@code ExtraAttributes.uuid}), if present. */
    public static Optional<String> getSkyblockUuid(ItemStack stack) {
        return Optional.ofNullable(getSkyblockUuidOrNull(stack));
    }

    /** Returns the Hypixel SkyBlock internal item ID ({@code ExtraAttributes.id}), or {@code null}. */
    public static String getSkyblockIdOrNull(ItemStack stack) {
        CompoundTag extra = readExtraAttributesReadOnly(stack);
        return readNonBlankString(extra, "id");
    }

    /** Returns the Hypixel SkyBlock internal item ID ({@code ExtraAttributes.id}), if present. */
    public static Optional<String> getSkyblockId(ItemStack stack) {
        return Optional.ofNullable(getSkyblockIdOrNull(stack));
    }

    /** Returns the item's SkyBlock enchantments map ({@code id -> level}), or an empty map. */
    public static Map<String, Integer> getEnchantments(ItemStack stack) {
        return readLevels(stack, "enchantments", false);
    }

    /** Returns the item's SkyBlock enchantments map with lowercase keys, or an empty map. */
    public static Map<String, Integer> getLowercaseEnchantments(ItemStack stack) {
        return readLevels(stack, "enchantments", true);
    }

    /** Returns the item's runes ({@code id -> level}), or an empty map. */
    public static Map<String, Integer> getRunes(ItemStack stack) {
        return readLevels(stack, "runes", false);
    }

    /** Returns the item's attributes ({@code id -> level}), or an empty map. Attribute shards have one. */
    public static Map<String, Integer> getAttributes(ItemStack stack) {
        return readLevels(stack, "attributes", false);
    }

    /** Returns how many stars the item has, with master stars. */
    public static int getStars(ItemStack stack) {
        CompoundTag extra = readExtraAttributesReadOnly(stack);
        if (extra == null) {
            return 0;
        }
        // Items that were not touched for a long time still have the old name.
        return Math.max(0, extra.getIntOr("upgrade_level", extra.getIntOr("dungeon_item_level", 0)));
    }

    /** Whether the lore says that it is a dungeon item (e.g. {@code LEGENDARY DUNGEON SWORD}). */
    public static boolean isDungeonItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null) {
            return false;
        }
        List<Component> lines = lore.lines();
        for (int i = lines.size() - 1; i >= 0; i--) {
            String stripped = TextUtil.stripColorCodes(lines.get(i).getString());
            int result = ItemRarity.checkDungeonRarityLine(stripped);
            if (result >= 0) {
                return result > 0;
            }
        }
        return false;
    }

    /** Returns the JSON that describes a pet ({@code ExtraAttributes.petInfo}), or {@code null}. */
    public static String getPetInfoOrNull(ItemStack stack) {
        return readNonBlankString(readExtraAttributesReadOnly(stack), "petInfo");
    }

    private static Map<String, Integer> readLevels(ItemStack stack, String tagName, boolean lowercaseKeys) {
        CompoundTag extra = readExtraAttributesReadOnly(stack);
        if (extra == null) {
            return Collections.emptyMap();
        }
        if (!(extra.get(tagName) instanceof CompoundTag levels) || levels.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Integer> result = HashMap.newHashMap(levels.size());
        for (String key : levels.keySet()) {
            Tag value = levels.get(key);
            if (value instanceof NumericTag numeric) {
                String mapKey = lowercaseKeys ? toLowerAsciiFast(key) : key;
                result.put(mapKey, numeric.intValue());
            }
        }
        return result;
    }

    private static String readNonBlankString(CompoundTag tag, String key) {
        if (tag == null) {
            return null;
        }
        Tag value = tag.get(key);
        if (value instanceof StringTag stringTag) {
            String s = stringTag.value();
            return s.isBlank() ? null : s;
        }
        return null;
    }

    private static String toLowerAsciiFast(String s) {
        for (int i = 0, len = s.length(); i < len; i++) {
            char c = s.charAt(i);
            if (c >= 'A' && c <= 'Z' || c > 0x7F) {
                return s.toLowerCase(Locale.ROOT);
            }
        }
        return s;
    }
}
