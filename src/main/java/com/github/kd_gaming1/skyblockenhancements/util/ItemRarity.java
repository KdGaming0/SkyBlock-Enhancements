package com.github.kd_gaming1.skyblockenhancements.util;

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

    private static final ItemRarity[] VALUES = values();

    /**
     * Parses a rarity keyword from a single stripped lore line using whole-word boundaries (so
     * words like {@code "Commonly"} do not falsely match {@code COMMON}), or returns {@code null}.
     */
    public static ItemRarity fromStrippedLineOrNull(String strippedLine) {
        if (strippedLine == null || strippedLine.isEmpty()) {
            return null;
        }
        long packed = scanRarity(strippedLine);
        return packed < 0L ? null : VALUES[(int) (packed >>> 32)];
    }

    /**
     * Parses a rarity keyword from a single stripped lore line using whole-word boundaries (so
     * words like {@code "Commonly"} do not falsely match {@code COMMON}).
     */
    public static Optional<ItemRarity> fromStrippedLine(String strippedLine) {
        return Optional.ofNullable(fromStrippedLineOrNull(strippedLine));
    }

    /**
     * Single-pass zero-allocation check for dungeon rarity lines.
     *
     * @return {@code -1} if the line has no rarity keyword, {@code 0} if it is a non-dungeon rarity
     *     line, or {@code 1} if it is a rarity line whose trailing item-type suffix contains
     *     {@code DUNGEON}.
     */
    public static int checkDungeonRarityLine(String strippedLine) {
        if (strippedLine == null || strippedLine.isEmpty()) {
            return -1;
        }
        long packed = scanRarity(strippedLine);
        if (packed < 0L) {
            return -1;
        }
        int start = (int) packed;
        int len = strippedLine.length();
        // Match "DUNGEON" case-insensitively anywhere in the trailing suffix (same as parseRarityLine().itemType().contains("DUNGEON")).
        for (int i = start, limit = len - 7; i <= limit; i++) {
            char c = strippedLine.charAt(i);
            if ((c == 'D' || c == 'd') && strippedLine.regionMatches(true, i, "DUNGEON", 0, 7)) {
                return 1;
            }
        }
        return 0;
    }

    /**
     * Extracts both the rarity and any trailing item-type text (e.g. {@code "DUNGEON SWORD"}) from
     * a stripped lore line, or returns {@code null} if no rarity keyword is present.
     */
    public static RarityLine parseRarityLineOrNull(String strippedLine) {
        if (strippedLine == null || strippedLine.isEmpty()) {
            return null;
        }
        long packed = scanRarity(strippedLine);
        if (packed < 0L) {
            return null;
        }
        ItemRarity found = VALUES[(int) (packed >>> 32)];
        int afterKeyword = (int) packed;
        String trailing;
        if (afterKeyword >= strippedLine.length()) {
            trailing = "";
        } else {
            // Strip trailing obfuscated recombobulator markers BEFORE uppercasing so already-uppercase
            // SkyBlock item types (e.g. "DUNGEON SWORD") avoid a throwaway uppercase allocation.
            trailing = stripRecombMarker(strippedLine.substring(afterKeyword).trim());
            if (!trailing.isEmpty()) {
                trailing = toUpperAsciiFast(trailing);
            }
        }
        return new RarityLine(found, trailing);
    }

    /**
     * Extracts both the rarity and any trailing item-type text (e.g. {@code "DUNGEON SWORD"}) from
     * a stripped lore line.
     */
    public static Optional<RarityLine> parseRarityLine(String strippedLine) {
        return Optional.ofNullable(parseRarityLineOrNull(strippedLine));
    }

    private static String toUpperAsciiFast(String s) {
        for (int i = 0, len = s.length(); i < len; i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || c > 0x7F) {
                return s.toUpperCase(Locale.ROOT);
            }
        }
        return s;
    }

    /**
     * Single-pass, zero-allocation case-sensitive (ALL-CAPS) whole-word scanner for all 11 rarity
     * keywords.
     *
     * <p>Returns {@code ((long) rarity.ordinal() << 32) | (matchEnd & 0xFFFFFFFFL)}, or {@code -1L}
     * if no keyword matches. Preserves longest-keyword priority (e.g. {@code VERY SPECIAL} before
     * {@code SPECIAL}, {@code UNCOMMON} before {@code COMMON}).
     */
    private static long scanRarity(String s) {
        int len = s.length();
        ItemRarity best = null;
        int bestEnd = -1;
        boolean inWord = false;

        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            boolean isWordChar = isAsciiLetterOrDigit(c) || (c > 127 && Character.isLetterOrDigit(c));
            if (!isWordChar) {
                inWord = false;
                continue;
            }
            if (inWord) {
                continue;
            }
            inWord = true;

            ItemRarity candidate = matchCandidateAt(s, i, len, c);
            if (candidate != null
                    && (best == null || candidate.keyword.length() > best.keyword.length())) {
                best = candidate;
                bestEnd = i + candidate.keyword.length();
                if (best == VERY_SPECIAL) {
                    break; // Longest possible keyword (12 chars)
                }
            }
        }

        return best == null ? -1L : (((long) best.ordinal()) << 32) | (bestEnd & 0xFFFFFFFFL);
    }

    private static ItemRarity matchCandidateAt(String s, int pos, int len, char firstUpper) {
        return switch (firstUpper) {
            case 'V' -> matchesWord(s, pos, len, "VERY SPECIAL") ? VERY_SPECIAL : null;
            case 'L' -> matchesWord(s, pos, len, "LEGENDARY") ? LEGENDARY : null;
            case 'U' -> {
                if (matchesWord(s, pos, len, "UNCOMMON")) {
                    yield UNCOMMON;
                }
                yield matchesWord(s, pos, len, "ULTIMATE") ? ULTIMATE : null;
            }
            case 'S' -> matchesWord(s, pos, len, "SPECIAL") ? SPECIAL : null;
            case 'C' -> matchesWord(s, pos, len, "COMMON") ? COMMON : null;
            case 'M' -> matchesWord(s, pos, len, "MYTHIC") ? MYTHIC : null;
            case 'D' -> matchesWord(s, pos, len, "DIVINE") ? DIVINE : null;
            case 'A' -> matchesWord(s, pos, len, "ADMIN") ? ADMIN : null;
            case 'R' -> matchesWord(s, pos, len, "RARE") ? RARE : null;
            case 'E' -> matchesWord(s, pos, len, "EPIC") ? EPIC : null;
            default -> null;
        };
    }

    private static boolean matchesWord(String s, int pos, int len, String upperKeyword) {
        int kLen = upperKeyword.length();
        int end = pos + kLen;
        if (end > len) {
            return false;
        }
        if (end < len) {
            char next = s.charAt(end);
            if (isAsciiLetterOrDigit(next) || (next > 127 && Character.isLetterOrDigit(next))) {
                return false;
            }
        }
        for (int j = 1; j < kLen; j++) {
            if (s.charAt(pos + j) != upperKeyword.charAt(j)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isAsciiLetterOrDigit(char c) {
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
    }

    private static String stripRecombMarker(String text) {
        // Recombobulated rarity lines wrap the line in a single obfuscated char ("a LEGENDARY SWORD a"
        // or "a MYTHIC a" when there is no item-type suffix).
        if (text.length() == 1) {
            return "";
        }
        if (text.length() >= 2 && text.charAt(text.length() - 2) == ' ') {
            return text.substring(0, text.length() - 2).trim();
        }
        return text;
    }

    public record RarityLine(ItemRarity rarity, String itemType) {}
}
