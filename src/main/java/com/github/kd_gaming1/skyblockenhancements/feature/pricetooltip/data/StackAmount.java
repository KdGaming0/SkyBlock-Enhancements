package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/** How many items a stack stands for. In sacks, Bazaar orders, the Hunting Box and the composter only the lore says so. */
public final class StackAmount {

    private static final String OFFER_AMOUNT = "Offer amount: ";
    private static final String ORDER_AMOUNT = "Order amount: ";
    private static final String AMOUNT = "Amount: ";
    private static final String COMPOST_AVAILABLE = "Compost Available: ";
    private static final String STORED = "Stored: ";
    private static final String OWNED = "Owned: ";

    private StackAmount() {}

    /** At least 1. */
    public static long of(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 1;
        }
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            List<Component> lines = lore.lines();
            StringBuilder scratch = null;
            for (int i = 0, size = lines.size(); i < size; i++) {
                Component comp = lines.get(i);
                CharSequence line;
                if (comp.getSiblings().isEmpty()
                        && comp.getContents() instanceof PlainTextContents.LiteralContents literal) {
                    String raw = literal.text();
                    if (raw.indexOf(':') < 0) {
                        continue;
                    }
                    int firstSection = raw.indexOf('§');
                    if (firstSection < 0) {
                        line = raw;
                    } else {
                        if (scratch == null) {
                            scratch = new StringBuilder(raw.length());
                        } else {
                            scratch.setLength(0);
                        }
                        stripInto(raw, firstSection, scratch);
                        line = scratch;
                    }
                } else {
                    if (scratch == null) {
                        scratch = new StringBuilder(64);
                    } else {
                        scratch.setLength(0);
                    }
                    appendComponentStripped(comp, scratch);
                    if (indexOf(scratch, ':', 0, scratch.length()) < 0) {
                        continue;
                    }
                    line = scratch;
                }
                long amount = parseLine(line);
                if (amount > 0) {
                    return amount;
                }
            }
        }
        return Math.max(1, stack.getCount());
    }

    private static void appendComponentStripped(Component comp, StringBuilder out) {
        if (comp.getContents() instanceof PlainTextContents.LiteralContents literal) {
            appendStripped(literal.text(), out);
            List<Component> siblings = comp.getSiblings();
            for (int i = 0, size = siblings.size(); i < size; i++) {
                appendComponentStripped(siblings.get(i), out);
            }
        } else {
            appendStripped(comp.getString(), out);
        }
    }

    private static void appendStripped(String raw, StringBuilder out) {
        int first = raw.indexOf('§');
        if (first < 0) {
            out.append(raw);
            return;
        }
        stripInto(raw, first, out);
    }

    static long of(List<String> lore, int count) {
        for (int i = 0, size = lore.size(); i < size; i++) {
            String line = lore.get(i);
            if (line.indexOf(':') >= 0) {
                long amount = parseLine(line);
                if (amount > 0) {
                    return amount;
                }
            }
        }
        return Math.max(1, count);
    }

    private static void stripInto(String raw, int firstSection, StringBuilder out) {
        out.append(raw, 0, firstSection);
        int len = raw.length();
        for (int i = firstSection; i < len; i++) {
            char c = raw.charAt(i);
            if (c == '§' && i + 1 < len) {
                i++;
            } else {
                out.append(c);
            }
        }
    }

    private static long parseLine(CharSequence line) {
        int start = 0;
        int end = line.length();
        while (start < end && isWhitespace(line.charAt(start))) {
            start++;
        }
        while (end > start && isWhitespace(line.charAt(end - 1))) {
            end--;
        }
        if (start >= end) {
            return 0;
        }
        int numStart = matchAmountPrefix(line, start, end);
        if (numStart >= 0) {
            int numEnd = end;
            if (numEnd > numStart && line.charAt(numEnd - 1) == 'x') {
                numEnd--;
            }
            return parseScaledNumber(line, numStart, numEnd, true);
        }
        if (startsWith(line, start, end, STORED)) {
            int pos = start + STORED.length();
            int slash = indexOf(line, '/', pos, end);
            if (slash > pos && slash + 1 < end) {
                return parseScaledNumber(line, pos, slash, true);
            }
            return 0;
        }
        int owned = indexOf(line, OWNED, start, end);
        if (owned >= 0) {
            int pos = owned + OWNED.length();
            int numEnd = pos;
            while (numEnd < end) {
                char c = line.charAt(numEnd);
                if ((c >= '0' && c <= '9') || c == ',') {
                    numEnd++;
                } else {
                    break;
                }
            }
            if (numEnd > pos && startsWith(line, numEnd, end, " Shard")) {
                return parseScaledNumber(line, pos, numEnd, false);
            }
        }
        return 0;
    }

    private static int matchAmountPrefix(CharSequence line, int start, int end) {
        char first = line.charAt(start);
        if (first == 'O') {
            if (startsWith(line, start, end, OFFER_AMOUNT)) {
                return start + OFFER_AMOUNT.length();
            }
            if (startsWith(line, start, end, ORDER_AMOUNT)) {
                return start + ORDER_AMOUNT.length();
            }
        } else if (first == 'A' && startsWith(line, start, end, AMOUNT)) {
            return start + AMOUNT.length();
        } else if (first == 'C' && startsWith(line, start, end, COMPOST_AVAILABLE)) {
            return start + COMPOST_AVAILABLE.length();
        }
        return -1;
    }

    private static long parseScaledNumber(CharSequence s, int from, int to, boolean allowUnit) {
        if (from >= to) {
            return 0;
        }
        long scale = 1;
        if (allowUnit) {
            scale = switch (s.charAt(to - 1)) {
                case 'k', 'K' -> {
                    to--;
                    yield 1_000L;
                }
                case 'm', 'M' -> {
                    to--;
                    yield 1_000_000L;
                }
                case 'b', 'B' -> {
                    to--;
                    yield 1_000_000_000L;
                }
                default -> 1L;
            };
        }
        if (from >= to) {
            return 0;
        }
        long whole = 0;
        long frac = 0;
        double fracDiv = 1.0;
        boolean seenDot = false;
        boolean seenDigit = false;
        for (int i = from; i < to; i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                seenDigit = true;
                int d = c - '0';
                if (!seenDot) {
                    if (whole > (Long.MAX_VALUE - d) / 10) {
                        return parseFallback(s, from, to, scale);
                    }
                    whole = whole * 10 + d;
                } else {
                    if (fracDiv < 1e15) {
                        frac = frac * 10 + d;
                        fracDiv *= 10.0;
                    }
                }
            } else if (c == ',') {
                // Skip thousands separators (same as regex [\d,.]+ + replace(",", "")).
            } else if (c == '.' && allowUnit && !seenDot) {
                seenDot = true;
            } else {
                return 0;
            }
        }
        if (!seenDigit) {
            return 0;
        }
        if (!seenDot && whole <= Long.MAX_VALUE / scale) {
            return whole * scale;
        }
        return Math.round((whole + frac / fracDiv) * scale);
    }

    private static long parseFallback(CharSequence s, int from, int to, long scale) {
        StringBuilder sb = new StringBuilder(to - from);
        for (int i = from; i < to; i++) {
            char c = s.charAt(i);
            if (c != ',') {
                sb.append(c);
            }
        }
        try {
            return Math.round(Double.parseDouble(sb.toString()) * scale);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static boolean isWhitespace(char c) {
        return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\f' || c == '\u000B';
    }

    private static boolean startsWith(CharSequence s, int offset, int end, String prefix) {
        int len = prefix.length();
        if (offset + len > end) {
            return false;
        }
        for (int i = 0; i < len; i++) {
            if (s.charAt(offset + i) != prefix.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private static int indexOf(CharSequence s, char target, int from, int end) {
        for (int i = from; i < end; i++) {
            if (s.charAt(i) == target) {
                return i;
            }
        }
        return -1;
    }

    private static int indexOf(CharSequence s, String target, int from, int end) {
        int tLen = target.length();
        int limit = end - tLen;
        char first = target.charAt(0);
        for (int i = from; i <= limit; i++) {
            if (s.charAt(i) == first && startsWith(s, i, end, target)) {
                return i;
            }
        }
        return -1;
    }
}
