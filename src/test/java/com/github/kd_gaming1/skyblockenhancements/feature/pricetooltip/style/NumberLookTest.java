package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.NumberLook.Letters;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.NumberLook.Separators;
import java.math.BigDecimal;
import java.math.RoundingMode;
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

    @Test
    void fastPathMatchesBigDecimalAcrossEdgeCases() {
        double[] values = {
                0, -0.0, 0.004, 0.005, 0.125, 1.005, 9.995, 99.994, 99.995, 99.999,
                100, 100.05, 999.95, 1_358.3, 9_999.4, 9_999.4999, 9_999.5, 9_999.6, 10_000,
                10_049, 10_050, 86_931.2, 99_949, 99_950, 999_400, 999_500, 999_999,
                999_999_499, 999_999_500, 999_999_999, 1_420_000_000, 999_999_999_999.0,
                25_000_000_000_000.0, 1_500_000_000_000_000.0, -5.25, -12_345.6
        };
        for (int digits = NumberLook.MIN_DIGITS; digits <= NumberLook.MAX_DIGITS; digits++) {
            int d = digits;
            NumberLook look = LOOK.withDigits(d);
            for (double v : values) {
                assertEquals(referenceShort(v, d), look.format(v, false), () -> "short d=" + d + " v=" + v);
                assertEquals(referenceFull(v), look.format(v, true), () -> "full d=" + d + " v=" + v);
            }
        }
        for (long c : new long[] {0, 1, 9, 10, 999, 1_000, 71_680, 1_500_000, -42, Long.MAX_VALUE, Long.MIN_VALUE}) {
            assertEquals(referencePlain(BigDecimal.valueOf(c), 0), LOOK.formatCount(c), "count=" + c);
        }
    }

    private static String referenceFull(double value) {
        return referencePlain(BigDecimal.valueOf(value), value < 100 ? 2 : value < 10_000 ? 1 : 0);
    }

    private static String referenceShort(double value, int digits) {
        BigDecimal exact = BigDecimal.valueOf(value);
        if (exact.setScale(0, RoundingMode.HALF_UP).intValue() < 10_000 && value < 10_000) {
            return referencePlain(exact, value < 100 ? 2 : 0);
        }
        String[] suffixes = {"k", "M", "B", "T"};
        int thousands = 0;
        BigDecimal scaled = referenceRound(exact, digits);
        while (scaled.compareTo(BigDecimal.valueOf(1_000)) >= 0 && thousands < suffixes.length) {
            thousands++;
            scaled = referenceRound(exact.movePointLeft(3 * thousands), digits);
        }
        return referencePlain(scaled, Math.max(0, scaled.scale())) + suffixes[thousands - 1];
    }

    private static BigDecimal referenceRound(BigDecimal value, int digits) {
        int wholeDigits = Math.max(1, value.precision() - value.scale());
        return value.setScale(Math.max(0, digits - wholeDigits), RoundingMode.HALF_UP);
    }

    private static String referencePlain(BigDecimal value, int decimals) {
        BigDecimal rounded = value.setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros();
        String digits = rounded.abs().toPlainString();
        int point = digits.indexOf('.');
        String whole = point < 0 ? digits : digits.substring(0, point);
        StringBuilder text = new StringBuilder(rounded.signum() < 0 ? "-" : "");
        for (int i = 0; i < whole.length(); i++) {
            if (i > 0 && (whole.length() - i) % 3 == 0) {
                text.append(',');
            }
            text.append(whole.charAt(i));
        }
        if (point >= 0) {
            text.append('.').append(digits, point + 1, digits.length());
        }
        return text.toString();
    }
}
