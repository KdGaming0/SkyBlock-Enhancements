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
    private static final double[] POW10 = {1.0, 10.0, 100.0, 1_000.0, 10_000.0, 100_000.0};
    private static final double[] THOUSAND_POW = {1.0, 1e3, 1e6, 1e9, 1e12};
    private static final double TIE_EPS = 1e-9;
    /** Above this, double loses unit integer precision; fall back to BigDecimal. */
    private static final double FAST_LIMIT = 1e14;

    /** What goes between thousands and before decimals. The names are saved. */
    public enum Separators {
        COMMA_POINT(",", "."),
        POINT_COMMA(".", ","),
        SPACE_COMMA(" ", ","),
        APOSTROPHE_POINT("'", "."),
        NONE_POINT("", ".");

        private final String thousands;
        private final String decimal;
        private final char thousandsChar;
        private final char decimalChar;

        Separators(String thousands, String decimal) {
            this.thousands = thousands;
            this.decimal = decimal;
            this.thousandsChar = thousands.isEmpty() ? 0 : thousands.charAt(0);
            this.decimalChar = decimal.charAt(0);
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
        int decimals = value < 100 ? 2 : value < SHORT_FROM ? 1 : 0;
        String fast = tryPlainFast(value, decimals, "");
        return fast != null ? fast : plain(BigDecimal.valueOf(value), decimals);
    }

    public String format(double value) {
        if (Double.isFinite(value)) {
            double abs = Math.abs(value);
            if (abs < FAST_LIMIT) {
                // Rounded first, so that 9,999.6 is not written as 10,000 beside 10k.
                if (value < SHORT_FROM) {
                    if (value < SHORT_FROM - 0.5 - TIE_EPS) {
                        int decimals = value < 100 ? 2 : 0;
                        String fast = tryPlainFast(value, decimals, "");
                        if (fast != null) {
                            return fast;
                        }
                    } else if (value >= SHORT_FROM - 0.5 + TIE_EPS || value == SHORT_FROM - 0.5) {
                        String fast = tryShortenFast(value);
                        if (fast != null) {
                            return fast;
                        }
                    }
                } else {
                    String fast = tryShortenFast(value);
                    if (fast != null) {
                        return fast;
                    }
                }
            }
        }
        BigDecimal exact = BigDecimal.valueOf(value);
        if (exact.setScale(0, RoundingMode.HALF_UP).intValue() < SHORT_FROM && value < SHORT_FROM) {
            return plain(exact, value < 100 ? 2 : 0);
        }
        return shorten(exact);
    }

    /** All digits, for counting items. */
    public String formatCount(long count) {
        if (count == Long.MIN_VALUE) {
            return plain(BigDecimal.valueOf(count), 0);
        }
        return formatScaled(count < 0, Math.abs(count), 0, "");
    }

    private String tryShortenFast(double value) {
        boolean negative = value < 0;
        double abs = Math.abs(value);
        int maxThousands = letters.suffixes.length;
        int thousands = abs < 1e6 ? 1 : abs < 1e9 ? 2 : abs < 1e12 ? 3 : maxThousands;
        while (true) {
            double scaled = abs / THOUSAND_POW[thousands];
            int wholeDigits = scaled < 10 ? 1 : scaled < 100 ? 2 : scaled < 1_000 ? 3 : 4;
            int decimals = Math.max(0, digits - wholeDigits);
            long rounded = tryRoundHalfUp(scaled, decimals);
            if (rounded < 0) {
                return null;
            }
            if (thousands < maxThousands && rounded >= 1_000L * (long) POW10[decimals]) {
                thousands++;
                continue;
            }
            return formatScaled(negative, rounded, decimals, letters.suffixes[thousands - 1]);
        }
    }

    private String tryPlainFast(double value, int decimals, String suffix) {
        if (!Double.isFinite(value)) {
            return null;
        }
        double abs = Math.abs(value);
        if (abs * POW10[decimals] >= FAST_LIMIT) {
            return null;
        }
        long rounded = tryRoundHalfUp(abs, decimals);
        if (rounded < 0) {
            return null;
        }
        return formatScaled(value < 0 && rounded != 0, rounded, decimals, suffix);
    }

    /**
     * Rounds a non-negative {@code abs} to {@code decimals} places using HALF_UP, returning the
     * integer value {@code round(abs * 10^decimals)}, or {@code -1} if close enough to a {@code .5}
     * tie that IEEE-754 representation could differ from {@link BigDecimal#valueOf(double)}.
     */
    private static long tryRoundHalfUp(double abs, int decimals) {
        double scaled = decimals == 0 ? abs : abs * POW10[decimals];
        double floor = Math.floor(scaled);
        double frac = scaled - floor;
        if (frac != 0.5 && Math.abs(frac - 0.5) < TIE_EPS) {
            return -1L;
        }
        return (long) floor + (frac >= 0.5 ? 1L : 0L);
    }

    /** Formats {@code scaled / 10^decimals} directly right-to-left into a single char buffer with no trailing decimal zeros. */
    private String formatScaled(boolean negative, long scaled, int decimals, String suffix) {
        while (decimals > 0 && scaled % 10 == 0) {
            scaled /= 10;
            decimals--;
        }
        char[] buf = new char[32];
        int suffixLen = suffix.length();
        int pos = buf.length - suffixLen;
        for (int i = 0; i < suffixLen; i++) {
            buf[pos + i] = suffix.charAt(i);
        }
        if (decimals > 0) {
            for (int i = 0; i < decimals; i++) {
                buf[--pos] = (char) ('0' + (scaled % 10));
                scaled /= 10;
            }
            buf[--pos] = separators.decimalChar;
        }
        char sep = separators.thousandsChar;
        int group = 0;
        do {
            if (sep != 0 && group == 3) {
                buf[--pos] = sep;
                group = 0;
            }
            buf[--pos] = (char) ('0' + (scaled % 10));
            scaled /= 10;
            group++;
        } while (scaled > 0);
        if (negative) {
            buf[--pos] = '-';
        }
        return new String(buf, pos, buf.length - pos);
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
