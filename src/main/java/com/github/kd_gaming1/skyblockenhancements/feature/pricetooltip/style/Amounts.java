package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * For how many items a line has a price, and whether its numbers are written out. The first price is the main one,
 * and the others follow in brackets. There is always at least one.
 *
 * @param held all items of the stack, sack or order
 * @param stack a full one, for items that can have that
 */
public record Amounts(boolean one, boolean held, boolean stack, boolean fullNumbers) {

    private static final long FULL_STACK = 64;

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

    /** Never empty, and without doubles. {@code held} is how many items there are. */
    public List<Long> counts(long held, boolean canStack) {
        Set<Long> counts = new LinkedHashSet<>();
        if (one) {
            counts.add(1L);
        }
        if (this.held) {
            counts.add(held);
        }
        if (stack && canStack) {
            counts.add(FULL_STACK);
        }
        return counts.isEmpty() ? List.of(1L) : List.copyOf(counts);
    }
}
