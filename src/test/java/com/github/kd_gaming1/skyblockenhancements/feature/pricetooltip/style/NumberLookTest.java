package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.NumberLook.Letters;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.NumberLook.Separators;
import org.junit.jupiter.api.Test;

class NumberLookTest {

    private static final NumberLook LOOK = NumberLook.DEFAULT;

    @Test
    void shortKeepsThreeDigits() {
        assertEquals("0.1", LOOK.format(0.1));
        assertEquals("23.55", LOOK.format(23.5477));
        assertEquals("1,358", LOOK.format(1358.3));
        assertEquals("9,999", LOOK.format(9999.4));
        assertEquals("10k", LOOK.format(9999.5));
        assertEquals("86.9k", LOOK.format(86_931.2));
        assertEquals("501M", LOOK.format(501_000_000));
        assertEquals("1.42B", LOOK.format(1_420_000_000));
        assertEquals("25T", LOOK.format(25_000_000_000_000.0));
        assertEquals("0", LOOK.format(0));
    }

    @Test
    void shortGoesToTheNextLetterWhenRoundingUp() {
        assertEquals("999k", LOOK.format(999_400));
        assertEquals("1M", LOOK.format(999_500));
        assertEquals("1B", LOOK.format(999_999_999));
        assertEquals("99.9k", LOOK.format(99_949));
        assertEquals("100k", LOOK.format(99_950));
    }

    @Test
    void digitsAndLettersCanBeChosen() {
        assertEquals("87k", LOOK.withDigits(2).format(86_931.2));
        assertEquals("501M", LOOK.withDigits(2).format(501_000_000));
        assertEquals("86.931k", LOOK.withDigits(5).format(86_931.2));
        assertEquals("999.5k", LOOK.withDigits(4).format(999_500));
        assertEquals("86.9K", LOOK.withLetters(Letters.UPPER).format(86_931.2));
        assertEquals("1.42b", LOOK.withLetters(Letters.LOWER).format(1_420_000_000));
        assertEquals(NumberLook.MAX_DIGITS, LOOK.withDigits(99).digits());
    }

    @Test
    void fullKeepsAllDigits() {
        assertEquals("0.13", LOOK.format(0.125, true));
        assertEquals("1,358.3", LOOK.format(1358.3, true));
        assertEquals("86,931", LOOK.format(86_931.2, true));
        assertEquals("1,420,000,000", LOOK.format(1_420_000_000, true));
        assertEquals("100", LOOK.format(100, true));
        assertEquals("71,680", LOOK.formatCount(71_680));
    }

    @Test
    void separatorsAreUsedEverywhere() {
        assertEquals("1.234,5", LOOK.withSeparators(Separators.POINT_COMMA).format(1234.5, true));
        assertEquals("86,9k", LOOK.withSeparators(Separators.POINT_COMMA).format(86_931.2));
        assertEquals("1 234 567", LOOK.withSeparators(Separators.SPACE_COMMA).format(1_234_567, true));
        assertEquals("1'234.5", LOOK.withSeparators(Separators.APOSTROPHE_POINT).format(1234.5, true));
        assertEquals("1234567", LOOK.withSeparators(Separators.NONE_POINT).format(1_234_567, true));
    }
}
