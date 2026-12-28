package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import java.util.List;

/**
 * For how many items a line has a price, and whether its numbers are written out. The first price is the main one,
 * and the others follow in brackets. There is always at least one.
 *
 * @param held all items of the stack, sack or order
 * @param stack a full one, for items that can have that
 */
public record Amounts(boolean one, boolean held, boolean stack, boolean fullNumbers) {

    public Amounts {
        one = one || !held && !stack;
    }

    public Amounts withFullNumbers(boolean fullNumbers) {
        return new Amounts(one, held, stack, fullNumbers);
    }

    /** Whether both have a price for the same items, also if they write numbers differently. */
    public boolean hasCountsOf(Amounts other) {
        return one == other.one && held == other.held && stack == other.stack;
    }

    public Amounts withCountsOf(Amounts other) {
        return new Amounts(other.one, other.held, other.stack, fullNumbers);
    }

    /**
     * Writes the distinct counts (1 to 3 entries) into {@code out} without boxing or collection allocation,
     * returning the number of entries written.
     */
    public int fillCounts(long held, long fullStack, long[] out) {
        int n = 0;
        if (one) {
            out[n++] = 1L;
        }
        if (this.held && (n == 0 || out[0] != held)) {
            out[n++] = held;
        }
        if (stack && fullStack > 1) {
            boolean dup = (n > 0 && out[0] == fullStack) || (n > 1 && out[1] == fullStack);
            if (!dup) {
                out[n++] = fullStack;
            }
        }
        if (n == 0) {
            out[n++] = 1L;
        }
        return n;
    }

    /** Never empty, and without doubles. {@code held} is how many items there are, and {@code fullStack} 1 for none. */
    public List<Long> counts(long held, long fullStack) {
        long[] buf = new long[3];
        int n = fillCounts(held, fullStack, buf);
        return switch (n) {
            case 1 -> List.of(buf[0]);
            case 2 -> List.of(buf[0], buf[1]);
            default -> List.of(buf[0], buf[1], buf[2]);
        };
    }
}
