package com.github.kd_gaming1.skyblockenhancements.util;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemRarityTest {

    @Test
    void matchesLongestRarityKeywordFirst() {
        assertEquals(Optional.of(ItemRarity.UNCOMMON), ItemRarity.fromStrippedLine("UNCOMMON SWORD"));
        assertEquals(Optional.of(ItemRarity.VERY_SPECIAL), ItemRarity.fromStrippedLine("VERY SPECIAL HATCCESSORY"));
        assertEquals(Optional.of(ItemRarity.MYTHIC), ItemRarity.fromStrippedLine("a MYTHIC DUNGEON SWORD a"));
    }

    @Test
    void ignoresSubstringsInsideOtherWordsAndLowercaseProse() {
        assertEquals(Optional.empty(), ItemRarity.fromStrippedLine("Commonly found in the Hub"));
        assertEquals(Optional.empty(), ItemRarity.fromStrippedLine("A specialized tool"));
        assertEquals(Optional.empty(), ItemRarity.fromStrippedLine("Rarely drops from mobs"));
        assertEquals(Optional.empty(), ItemRarity.fromStrippedLine("This is a rare drop"));
        assertEquals(Optional.empty(), ItemRarity.fromStrippedLine("Grants a special bonus"));
    }

    @Test
    void extractsItemTypeAndStripsRecombMarker() {
        var normal = ItemRarity.parseRarityLine("LEGENDARY DUNGEON SWORD").orElseThrow();
        assertEquals(ItemRarity.LEGENDARY, normal.rarity());
        assertEquals("DUNGEON SWORD", normal.itemType());

        var recomb = ItemRarity.parseRarityLine("a MYTHIC BOW a").orElseThrow();
        assertEquals(ItemRarity.MYTHIC, recomb.rarity());
        assertEquals("BOW", recomb.itemType());

        var recombNoType = ItemRarity.parseRarityLine("a MYTHIC a").orElseThrow();
        assertEquals(ItemRarity.MYTHIC, recombNoType.rarity());
        assertEquals("", recombNoType.itemType());
    }

    @Test
    void comparesSeverityThresholdsAndHasRgbColors() {
        assertTrue(ItemRarity.LEGENDARY.isAtLeast(ItemRarity.RARE));
        assertTrue(ItemRarity.RARE.isAtLeast(ItemRarity.RARE));
        assertFalse(ItemRarity.UNCOMMON.isAtLeast(ItemRarity.RARE));
        assertEquals(0xFFAA00, ItemRarity.LEGENDARY.rgb());
        assertEquals(0xFF55FF, ItemRarity.MYTHIC.rgb());
    }
}
