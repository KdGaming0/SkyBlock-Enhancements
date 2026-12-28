package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * How coins and amounts are written. Short ones have {@code digits} digits and a letter from 10,000 on, such as
 * {@code 86.9k}.
 */
public record NumberLook(int digits, Separators separators, Letters letters) {

    public static final int MIN_DIGITS = 2;
    public static final int MAX_DIGITS = 5;
    public static final NumberLook DEFAULT = new NumberLook(3, Separators.COMMA_POINT, Letters.MIXED);

    private static final int SHORT_FROM = 10_000;

    /** What goes between thousands and before decimals. The names are saved. */
    public enum Separators {
        COMMA_POINT(",", "."),
        POINT_COMMA(".", ","),
        SPACE_COMMA(" ", ","),
        APOSTROPHE_POINT("'", "."),
        NONE_POINT("", ".");

        private final String thousands;
        private final String decimal;

        Separators(String thousands, String decimal) {
            this.thousands = thousands;
            this.decimal = decimal;
        }
    }

    /** For thousands, millions, billions and trillions. The names are saved. */
    public enum Letters {
        MIXED("k", "M", "B", "T"),
        UPPER("K", "M", "B", "T"),
        LOWER("k", "m", "b", "t");

        private final String[] suffixes;

        Letters(String... suffixes) {
            this.suffixes = suffixes;
        }
    }

    public NumberLook {
        digits = digits == 0 ? 3 : Math.clamp(digits, MIN_DIGITS, MAX_DIGITS);
        separators = separators != null ? separators : Separators.COMMA_POINT;
        letters = letters != null ? letters : Letters.MIXED;
    }

    public NumberLook withDigits(int digits) {
        return new NumberLook(digits, separators, letters);
    }

    public NumberLook withSeparators(Separators separators) {
        return new NumberLook(digits, separators, letters);
    }

    public NumberLook withLetters(Letters letters) {
        return new NumberLook(digits, separators, letters);
    }

    /** With all digits if {@code full}. */
    public String format(double value, boolean full) {
        return full ? formatFull(value) : format(value);
    }

    private String formatFull(double value) {
        return plain(BigDecimal.valueOf(value), value < 100 ? 2 : value < SHORT_FROM ? 1 : 0);
    }

    public String format(double value) {
        BigDecimal exact = BigDecimal.valueOf(value);
        // Rounded first, so that 9,999.6 is not written as 10,000 beside 10k.
        if (exact.setScale(0, RoundingMode.HALF_UP).intValue() < SHORT_FROM && value < SHORT_FROM) {
            return plain(exact, value < 100 ? 2 : 0);
        }
        return shorten(exact);
    }

    /** All digits, for counting items. */
    public String formatCount(long count) {
        return plain(BigDecimal.valueOf(count), 0);
    }

    private String shorten(BigDecimal value) {
        int thousands = 0;
        BigDecimal scaled = round(value);
        while (scaled.compareTo(BigDecimal.valueOf(1_000)) >= 0 && thousands < letters.suffixes.length) {
            thousands++;
            scaled = round(value.movePointLeft(3 * thousands));
        }
        return plain(scaled, Math.max(0, scaled.scale())) + letters.suffixes[thousands - 1];
    }

    /** To {@link #digits}, but never less than whole numbers. */
    private BigDecimal round(BigDecimal value) {
        int wholeDigits = Math.max(1, value.precision() - value.scale());
        return value.setScale(Math.max(0, digits - wholeDigits), RoundingMode.HALF_UP);
    }

    /** Without zeros at the end of the decimals. */
    private String plain(BigDecimal value, int decimals) {
        BigDecimal rounded = value.setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros();
        String digits = rounded.abs().toPlainString();
        int point = digits.indexOf('.');
        String whole = point < 0 ? digits : digits.substring(0, point);
        StringBuilder text = new StringBuilder(rounded.signum() < 0 ? "-" : "");
        for (int i = 0; i < whole.length(); i++) {
            if (i > 0 && (whole.length() - i) % 3 == 0) {
                text.append(separators.thousands);
            }
            text.append(whole.charAt(i));
        }
        if (point >= 0) {
            text.append(separators.decimal).append(digits, point + 1, digits.length());
        }
        return text.toString();
    }
}
