package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class StackAmountTest {

    @Test
    void readsAmountsFromMenus() {
        assertAmount(71_680, "Offer amount: 71,680x");
        assertAmount(1_024, "Order amount: 1,024x");
        assertAmount(320, " Amount: 320");
        assertAmount(5_120, "Stored: 5,120/20.2k");
        assertAmount(20_200, "Stored: 20.2k/20.2k");
        assertAmount(1_200, "Owned: 1,200 Shards");
        assertAmount(1, "Owned: 1 Shard");
        assertAmount(1_500_000, "Compost Available: 1.5M");
    }

    @Test
    void otherwiseUsesTheStack() {
        assertAmount(16, "Damage: +100");
        assertAmount(16, "Stored: 0/2,240");
        assertAmount(16, "Amount: ...");
        assertAmount(16, "Minimum Amount: 5 per order");
        assertEquals(16, StackAmount.of(List.of(), 16));
        assertEquals(1, StackAmount.of(List.of(), 0));
    }

    private static void assertAmount(long expected, String line) {
        assertEquals(expected, StackAmount.of(List.of("Some lore", line), 16));
    }
}
