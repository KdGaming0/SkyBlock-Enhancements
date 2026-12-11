package com.github.kd_gaming1.skyblockenhancements.util;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;

/**
 * SkyBlock item rarity in ascending order so {@link #ordinal()} doubles as a severity rank
 * ({@code COMMON} lowest, {@code ADMIN} highest), along with each tier's official RGB display
 * color.
 */
public enum ItemRarity {
    COMMON("COMMON", "Common", 0xFFFFFF),
    UNCOMMON("UNCOMMON", "Uncommon", 0x55FF55),
    RARE("RARE", "Rare", 0x5555FF),
    EPIC("EPIC", "Epic", 0xAA00AA),
    LEGENDARY("LEGENDARY", "Legendary", 0xFFAA00),
    MYTHIC("MYTHIC", "Mythic", 0xFF55FF),
    DIVINE("DIVINE", "Divine", 0x55FFFF),
    SPECIAL("SPECIAL", "Special", 0xFF5555),
    VERY_SPECIAL("VERY SPECIAL", "Very Special", 0xFF5555),
    ULTIMATE("ULTIMATE", "Ultimate", 0xAA0000),
    ADMIN("ADMIN", "Admin", 0xAA0000);

    private final String keyword;
    private final String displayName;
    private final int rgb;

    ItemRarity(String keyword, String displayName, int rgb) {
        this.keyword = keyword;
        this.displayName = displayName;
        this.rgb = rgb;
    }

    /** The uppercase lore keyword that identifies this rarity. */
    public String keyword() {
        return keyword;
    }

    /** Human-readable name for feedback messages (e.g. {@code "Very Special"}). */
    public String displayName() {
        return displayName;
    }

    /** Official SkyBlock/Minecraft RGB color ({@code 0xRRGGBB}) for this rarity tier. */
    public int rgb() {
        return rgb;
    }

    /** {@code true} if this rarity is at or above {@code minimum}. */
    public boolean isAtLeast(ItemRarity minimum) {
        return minimum != null && this.ordinal() >= minimum.ordinal();
    }

    /** Longest-first so {@code VERY SPECIAL} beats {@code SPECIAL} and {@code UNCOMMON} beats {@code COMMON}. */
    private static final ItemRarity[] BY_KEYWORD_LENGTH_DESC =
            Arrays.stream(values())
                    .sorted(Comparator.comparingInt((ItemRarity r) -> r.keyword.length()).reversed())
                    .toArray(ItemRarity[]::new);

    /**
     * Parses a rarity keyword from a single stripped lore line using whole-word boundaries (so
     * words like {@code "Commonly"} do not falsely match {@code COMMON}).
     */
    public static Optional<ItemRarity> fromStrippedLine(String strippedLine) {
        if (strippedLine == null || strippedLine.isBlank()) {
            return Optional.empty();
        }
        String upper = strippedLine.toUpperCase(Locale.ROOT);
        for (ItemRarity rarity : BY_KEYWORD_LENGTH_DESC) {
            int idx = findWholeWord(upper, rarity.keyword);
            if (idx >= 0) {
                return Optional.of(rarity);
            }
        }
        return Optional.empty();
    }

    /**
     * Extracts both the rarity and any trailing item-type text (e.g. {@code "DUNGEON SWORD"}) from
     * a stripped lore line.
     */
    public static Optional<RarityLine> parseRarityLine(String strippedLine) {
        if (strippedLine == null || strippedLine.isBlank()) {
            return Optional.empty();
        }
        String upper = strippedLine.toUpperCase(Locale.ROOT);
        for (ItemRarity rarity : BY_KEYWORD_LENGTH_DESC) {
            int idx = findWholeWord(upper, rarity.keyword);
            if (idx >= 0) {
                String trailing = upper.substring(idx + rarity.keyword.length()).trim();
                // Strip trailing obfuscated recombobulator markers (e.g. "a" / symbols left after §k)
                trailing = stripRecombMarker(trailing);
                return Optional.of(new RarityLine(rarity, trailing));
            }
        }
        return Optional.empty();
    }

    private static int findWholeWord(String haystack, String needle) {
        int start = 0;
        int nLen = needle.length();
        int hLen = haystack.length();
        while (start <= hLen - nLen) {
            int idx = haystack.indexOf(needle, start);
            if (idx < 0) {
                return -1;
            }
            boolean leftOk = idx == 0 || !Character.isLetterOrDigit(haystack.charAt(idx - 1));
            int end = idx + nLen;
            boolean rightOk = end == hLen || !Character.isLetterOrDigit(haystack.charAt(end));
            if (leftOk && rightOk) {
                return idx;
            }
            start = idx + 1;
        }
        return -1;
    }

    private static String stripRecombMarker(String text) {
        // Recombobulated rarity lines wrap the line in a single obfuscated char ("a LEGENDARY SWORD a").
        if (text.length() >= 2 && text.charAt(text.length() - 2) == ' ') {
            return text.substring(0, text.length() - 2).trim();
        }
        return text;
    }

    public record RarityLine(ItemRarity rarity, String itemType) {}
}
