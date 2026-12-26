package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

import net.minecraft.locale.Language;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Resolves missing and non-maxed enchantments for a SkyBlock item against an {@link EnchantCatalog}.
 *
 * <p>Mutually exclusive enchant pools (e.g. Sharpness vs. Smite) are indexed once per catalog
 * snapshot and evaluated with a {@link BitSet}. Ultimate enchantments are collapsed into a single
 * localized placeholder entry whenever the item supports ultimates and has none.
 */
final class MissingEnchantResolver {

    private static final String ULTIMATE_PREFIX = "ultimate_";
    private static final String ULTIMATE_KEY =
            "skyblock_enhancements.missing_enchants.ultimate_placeholder";
    private static final String ULTIMATE_FALLBACK = "Ultimate enchant";
    private static final String[] ROMAN = {
            "", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"
    };

    private final EnchantCatalog catalog;
    private final Map<String, int[]> poolIdsByEnchant = new HashMap<>();
    private final Map<String, String> prettyNameCache = new HashMap<>(64);
    private final Map<String, String> normalizedKeyCache = new HashMap<>(64);
    private int poolCount;

    MissingEnchantResolver(EnchantCatalog catalog) {
        this.catalog = catalog;
        loadPools();
    }

    boolean supportsItemType(String itemType) {
        return catalog.hasItemType(itemType);
    }

    List<String> findMissingEnchantNames(String itemType, Set<String> currentEnchants) {
        return findMissingEnchantNames(itemType, currentEnchants, Set.of());
    }

    List<String> findMissingEnchantNames(
            String itemType, Set<String> currentEnchants, Set<String> normalizedExclusions) {
        List<String> possibleEnchants = catalog.getEnchants(itemType);
        if (possibleEnchants.isEmpty()) {
            return List.of();
        }

        if (currentEnchants.contains(HoveredEnchantReader.ONE_FOR_ALL)) {
            return List.of();
        }

        boolean useBitMask = poolCount <= 64;
        long satisfiedMask = useBitMask ? buildSatisfiedPoolsMask(currentEnchants) : 0L;
        BitSet satisfiedPools = useBitMask ? null : buildSatisfiedPools(currentEnchants);
        boolean itemSupportsUltimate = false;
        boolean hasUltimateOnItem = hasUltimateEnchant(currentEnchants);

        List<String> missing = new ArrayList<>();
        for (String enchantId : possibleEnchants) {
            if (isUltimateEnchant(enchantId)) {
                itemSupportsUltimate = true;
                continue;
            }
            if (isMissingEnchant(enchantId, currentEnchants, satisfiedMask, satisfiedPools)) {
                String pretty = toPrettyName(enchantId);
                if (!isExcluded(enchantId, pretty, normalizedExclusions)) {
                    missing.add(pretty);
                }
            }
        }

        if (itemSupportsUltimate && !hasUltimateOnItem) {
            String ultimateLabel =
                    Language.getInstance().getOrDefault(ULTIMATE_KEY, ULTIMATE_FALLBACK);
            if (!isUltimateExcluded(ultimateLabel, normalizedExclusions)) {
                missing.add(ultimateLabel);
            }
        }

        missing.sort(String.CASE_INSENSITIVE_ORDER);
        return missing;
    }

    List<String> findNotMaxedEnchantNames(Map<String, Integer> currentEnchants) {
        return findNotMaxedEnchantNames(
                currentEnchants, NotMaxedLevelTarget.ABSOLUTE_MAX, Set.of());
    }

    List<String> findNotMaxedEnchantNames(
            Map<String, Integer> currentEnchants,
            NotMaxedLevelTarget target,
            Set<String> normalizedExclusions) {
        if (currentEnchants.isEmpty()) {
            return List.of();
        }

        List<String> notMaxed = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : currentEnchants.entrySet()) {
            String id = entry.getKey();
            int currentLevel = entry.getValue();
            int maxLevel = catalog.getMaxLevel(id, target);
            if (maxLevel > 0 && currentLevel < maxLevel) {
                String pretty = toPrettyName(id);
                if (!isExcluded(id, pretty, normalizedExclusions)) {
                    notMaxed.add(pretty + " " + toRoman(currentLevel) + "→" + toRoman(maxLevel));
                }
            }
        }

        notMaxed.sort(String.CASE_INSENSITIVE_ORDER);
        return notMaxed;
    }

    /** Normalizes a user-configured exclusion list into a fast lookup set. */
    static Set<String> normalizeExclusions(Collection<String> rawEntries) {
        if (rawEntries == null || rawEntries.isEmpty()) {
            return Set.of();
        }
        Set<String> normalized = new HashSet<>(rawEntries.size());
        for (String entry : rawEntries) {
            String key = normalizeKey(entry);
            if (!key.isEmpty()) {
                normalized.add(key);
            }
        }
        return normalized.isEmpty() ? Set.of() : Set.copyOf(normalized);
    }

    /** Normalizes display names and raw enchant IDs into a common lowercase space-separated key. */
    static String normalizeKey(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length());
        boolean prevSpace = true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '_' || c == '-' || Character.isWhitespace(c)) {
                if (!prevSpace) {
                    out.append(' ');
                    prevSpace = true;
                }
            } else {
                out.append(Character.toLowerCase(c));
                prevSpace = false;
            }
        }
        if (out.length() > 0 && out.charAt(out.length() - 1) == ' ') {
            out.setLength(out.length() - 1);
        }
        return out.toString();
    }

    private boolean isExcluded(
            String enchantId, String prettyName, Set<String> normalizedExclusions) {
        if (normalizedExclusions.isEmpty()) {
            return false;
        }
        String normId = normalizedKeyCache.computeIfAbsent(enchantId, MissingEnchantResolver::normalizeKey);
        if (normalizedExclusions.contains(normId)) {
            return true;
        }
        String normPretty = normalizedKeyCache.computeIfAbsent(prettyName, MissingEnchantResolver::normalizeKey);
        return normalizedExclusions.contains(normPretty);
    }

    private static boolean isUltimateExcluded(
            String ultimateLabel, Set<String> normalizedExclusions) {
        if (normalizedExclusions.isEmpty()) {
            return false;
        }
        return normalizedExclusions.contains(normalizeKey(ultimateLabel))
                || normalizedExclusions.contains("ultimate")
                || normalizedExclusions.contains("ultimate enchant");
    }

    private void loadPools() {
        List<List<String>> pools = catalog.getEnchantPools();
        poolCount = pools.size();
        Map<String, List<Integer>> temp = new HashMap<>();
        for (int poolId = 0; poolId < pools.size(); poolId++) {
            for (String enchantId : pools.get(poolId)) {
                temp.computeIfAbsent(enchantId, k -> new ArrayList<>(2)).add(poolId);
            }
        }
        for (Map.Entry<String, List<Integer>> entry : temp.entrySet()) {
            List<Integer> list = entry.getValue();
            int[] arr = new int[list.size()];
            for (int i = 0; i < list.size(); i++) {
                arr[i] = list.get(i);
            }
            poolIdsByEnchant.put(entry.getKey(), arr);
        }
    }

    private long buildSatisfiedPoolsMask(Set<String> currentEnchants) {
        long mask = 0L;
        for (String enchantId : currentEnchants) {
            int[] poolIds = poolIdsByEnchant.get(enchantId);
            if (poolIds != null) {
                for (int poolId : poolIds) {
                    mask |= (1L << poolId);
                }
            }
        }
        return mask;
    }

    private BitSet buildSatisfiedPools(Set<String> currentEnchants) {
        BitSet satisfiedPools = new BitSet(poolCount);
        for (String enchantId : currentEnchants) {
            int[] poolIds = poolIdsByEnchant.get(enchantId);
            if (poolIds != null) {
                for (int poolId : poolIds) {
                    satisfiedPools.set(poolId);
                }
            }
        }
        return satisfiedPools;
    }

    private boolean isMissingEnchant(
            String enchantId, Set<String> currentEnchants, long satisfiedMask, BitSet satisfiedPools) {
        if (currentEnchants.contains(enchantId)) {
            return false;
        }
        int[] poolIds = poolIdsByEnchant.get(enchantId);
        if (poolIds == null) {
            return true;
        }
        if (satisfiedPools == null) {
            for (int poolId : poolIds) {
                if ((satisfiedMask & (1L << poolId)) != 0L) {
                    return false;
                }
            }
        } else {
            for (int poolId : poolIds) {
                if (satisfiedPools.get(poolId)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isUltimateEnchant(String enchantId) {
        return enchantId.startsWith(ULTIMATE_PREFIX);
    }

    private static boolean hasUltimateEnchant(Set<String> currentEnchants) {
        for (String id : currentEnchants) {
            if (isUltimateEnchant(id)) {
                return true;
            }
        }
        return false;
    }

    private static String toRoman(int level) {
        return (level >= 1 && level < ROMAN.length) ? ROMAN[level] : String.valueOf(level);
    }

    private String toPrettyName(String enchantId) {
        return prettyNameCache.computeIfAbsent(enchantId, MissingEnchantResolver::formatEnchantName);
    }

    static String formatEnchantName(String enchantId) {
        String s = enchantId.toLowerCase(Locale.ROOT)
                .replace(ULTIMATE_PREFIX, "")
                .replace("turbo_", "turbo-")
                .replace('_', ' ')
                .trim();

        s = titleCase(s);
        return s.equalsIgnoreCase("pristine") ? "Prismatic" : s;
    }

    private static String titleCase(String input) {
        if (input.isEmpty()) {
            return input;
        }
        StringBuilder out = new StringBuilder(input.length());
        boolean capitalizeNext = true;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (Character.isWhitespace(c) || c == '-') {
                out.append(c);
                capitalizeNext = true;
            } else if (capitalizeNext) {
                out.append(Character.toUpperCase(c));
                capitalizeNext = false;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
