package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

import com.google.gson.Gson;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Immutable, validated snapshot of NEU's {@code constants/enchants.json}.
 *
 * <p>Parsing and validation run off the client thread inside {@link EnchantDataLoader}; once
 * constructed, all collections are deeply unmodifiable and safe to publish to the client thread.
 * Enchant IDs are normalized to lowercase so uppercase entries in NEU data (such as
 * {@code PROSECUTE}) match Hypixel's lowercase NBT keys.
 */
final class EnchantCatalog {

    private static final Map<String, String> ITEM_TYPE_FALLBACKS = Map.of(
            "SLAYER SWORD", "SWORD"
    );

    private final Map<String, List<String>> enchants;
    private final List<List<String>> pools;
    private final Map<String, Integer> maxLevels;
    private final Map<String, Integer> tableMaxLevels;

    private EnchantCatalog(EnchantData data) {
        Map<String, List<String>> types = new HashMap<>(data.enchants.size());
        data.enchants.forEach((type, names) -> {
            List<String> normalized = names.stream()
                    .map(id -> id.toLowerCase(Locale.ROOT))
                    .toList();
            types.put(type.toUpperCase(Locale.ROOT), normalized);
        });
        this.enchants = Map.copyOf(types);

        this.pools = data.enchant_pools.stream()
                .map(pool -> pool.stream().map(id -> id.toLowerCase(Locale.ROOT)).toList())
                .toList();

        Map<String, Integer> levels = new HashMap<>(data.enchants_xp_cost.size());
        data.enchants_xp_cost.forEach((id, costs) -> {
            // Copying rejects null entries before this snapshot can be published.
            levels.put(id.toLowerCase(Locale.ROOT), List.copyOf(costs).size());
        });
        this.maxLevels = Map.copyOf(levels);

        if (data.max_xp_table_levels != null && !data.max_xp_table_levels.isEmpty()) {
            Map<String, Integer> tableLevels = new HashMap<>(data.max_xp_table_levels.size());
            data.max_xp_table_levels.forEach((id, level) -> {
                if (id != null && level != null && level > 0) {
                    tableLevels.put(id.toLowerCase(Locale.ROOT), level);
                }
            });
            this.tableMaxLevels = Map.copyOf(tableLevels);
        } else {
            this.tableMaxLevels = Map.of();
        }
    }

    static EnchantCatalog parse(String json) {
        // Local Gson instance so adapter caches are GC'd after the one-time parse.
        EnchantData data = new Gson().fromJson(json, EnchantData.class);
        if (data == null
                || data.enchants == null || data.enchants.isEmpty()
                || data.enchant_pools == null
                || data.enchants_xp_cost == null || data.enchants_xp_cost.isEmpty()) {
            throw new IllegalArgumentException("Incomplete enchant data");
        }
        return new EnchantCatalog(data);
    }

    boolean hasItemType(String itemType) {
        return resolveItemType(itemType) != null;
    }

    List<String> getEnchants(String itemType) {
        String resolved = resolveItemType(itemType);
        return resolved == null ? List.of() : enchants.getOrDefault(resolved, List.of());
    }

    private String resolveItemType(String itemType) {
        if (itemType == null || itemType.isEmpty()) {
            return null;
        }
        String key = itemType.toUpperCase(Locale.ROOT);
        if (enchants.containsKey(key)) {
            return key;
        }
        String fallback = ITEM_TYPE_FALLBACKS.get(key);
        return (fallback != null && enchants.containsKey(fallback)) ? fallback : null;
    }

    List<List<String>> getEnchantPools() {
        return pools;
    }

    int getMaxLevel(String enchantId) {
        return getMaxLevel(enchantId, NotMaxedLevelTarget.ABSOLUTE_MAX);
    }

    int getMaxLevel(String enchantId, NotMaxedLevelTarget target) {
        if (enchantId == null || enchantId.isEmpty()) {
            return -1;
        }
        String key = enchantId.toLowerCase(Locale.ROOT);
        if (target == NotMaxedLevelTarget.TABLE_MAX) {
            Integer tableMax = tableMaxLevels.get(key);
            if (tableMax != null) {
                return tableMax;
            }
        }
        return maxLevels.getOrDefault(key, -1);
    }

    private static final class EnchantData {
        Map<String, List<String>> enchants;
        List<List<String>> enchant_pools;
        Map<String, List<Integer>> enchants_xp_cost;
        Map<String, Integer> max_xp_table_levels;
    }
}
