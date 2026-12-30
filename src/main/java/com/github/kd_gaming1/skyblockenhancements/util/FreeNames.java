package com.github.kd_gaming1.skyblockenhancements.util;

import java.util.function.IntFunction;
import java.util.function.Predicate;

/** Names for things in a list where each needs one of its own. */
public final class FreeNames {

    private FreeNames() {}

    public static String cut(String name, int maxLength) {
        return name.length() <= maxLength ? name : name.substring(0, maxLength).strip();
    }

    /** {@code name}, with a number after it if it is taken. */
    public static String free(String name, int maxLength, Predicate<String> isTaken) {
        String free = name;
        for (int number = 2; isTaken.test(free); number++) {
            String suffix = " " + number;
            free = cut(name, maxLength - suffix.length()) + suffix;
        }
        return free;
    }

    /** The first name with a number that is not taken. */
    public static String numbered(IntFunction<String> name, int firstNumber, Predicate<String> isTaken) {
        int number = firstNumber;
        while (isTaken.test(name.apply(number))) {
            number++;
        }
        return name.apply(number);
    }
}
