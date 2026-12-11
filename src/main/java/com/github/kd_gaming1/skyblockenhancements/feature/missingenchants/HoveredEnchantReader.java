package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

import com.github.kd_gaming1.skyblockenhancements.util.ItemRarity;
import com.github.kd_gaming1.skyblockenhancements.util.SkyblockItemUtil;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Extracts the item type and current enchantments from a hovered SkyBlock item.
 *
 * <p>Uses {@link ItemRarity#parseRarityLine(String)} to scan bottom-up for a known enchantable item
 * type and {@link SkyblockItemUtil#getEnchantments(ItemStack)} to read custom NBT enchantments.
 * Returns {@code null} for items without a recognized enchantable type or carrying One For All.
 */
final class HoveredEnchantReader {

    static final String ONE_FOR_ALL = "ultimate_one_for_all";

    HoveredItemInfo readHoveredItemInfo(
            ItemStack stack, List<Component> tooltipLines, Predicate<String> isKnownItemType) {
        String itemType = readItemType(tooltipLines, isKnownItemType);
        if (itemType == null) {
            return null;
        }

        // One For All overrides normal enchant rules, so missing/not-maxed warnings don't apply.
        Map<String, Integer> currentEnchants = readNormalizedEnchants(stack);
        if (currentEnchants.containsKey(ONE_FOR_ALL)) {
            return null;
        }

        return new HoveredItemInfo(itemType, currentEnchants);
    }

    private static Map<String, Integer> readNormalizedEnchants(ItemStack stack) {
        Map<String, Integer> raw = SkyblockItemUtil.getEnchantments(stack);
        if (raw.isEmpty()) {
            return Map.of();
        }
        Map<String, Integer> normalized = new HashMap<>(raw.size());
        raw.forEach((id, level) -> normalized.put(id.toLowerCase(Locale.ROOT), level));
        return normalized;
    }

    private static String readItemType(
            List<Component> tooltipLines, Predicate<String> isKnownItemType) {
        for (int i = tooltipLines.size() - 1; i >= 0; i--) {
            String stripped = TextUtil.stripColorCodes(tooltipLines.get(i).getString()).trim();
            Optional<ItemRarity.RarityLine> parsed = ItemRarity.parseRarityLine(stripped);
            if (parsed.isEmpty()) {
                continue;
            }
            String type = normalizeItemType(parsed.get().itemType());
            if (!type.isEmpty() && isKnownItemType.test(type)) {
                return type;
            }
        }
        return null;
    }

    private static String normalizeItemType(String rawType) {
        String type = rawType.trim();
        boolean changed = true;
        while (changed) {
            changed = false;
            if (type.startsWith("SHINY ")) {
                type = type.substring("SHINY ".length()).trim();
                changed = true;
            } else if (type.startsWith("DUNGEON ")) {
                type = type.substring("DUNGEON ".length()).trim();
                changed = true;
            }
        }
        return type;
    }

    record HoveredItemInfo(String itemType, Map<String, Integer> currentEnchants) {}
}
