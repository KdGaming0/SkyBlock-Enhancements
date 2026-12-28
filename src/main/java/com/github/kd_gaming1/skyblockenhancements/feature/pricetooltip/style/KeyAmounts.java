package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

/** The {@link Amounts} without a key, and while one is held. */
public record KeyAmounts(Amounts normal, Amounts shift, Amounts ctrl) {

    public enum Key {
        NORMAL,
        SHIFT,
        CTRL
    }

    private static final Amounts ONE_AND_HELD = new Amounts(true, true, false, false);
    private static final Amounts STACK = new Amounts(false, false, true, false);
    private static final Amounts ALL = new Amounts(true, true, true, false);
    public static final KeyAmounts DEFAULT = new KeyAmounts(ONE_AND_HELD, STACK, ALL);

    public KeyAmounts {
        normal = normal != null ? normal : ONE_AND_HELD;
        shift = shift != null ? shift : STACK;
        ctrl = ctrl != null ? ctrl : ALL;
    }

    public Amounts at(HeldKeys keys) {
        return at(keys.forAmounts());
    }

    public Amounts at(Key key) {
        return switch (key) {
            case NORMAL -> normal;
            case SHIFT -> shift;
            case CTRL -> ctrl;
        };
    }

    /** Writes numbers like these, but keeps which prices there are in {@code other}. */
    KeyAmounts withCountsOf(KeyAmounts other) {
        return new KeyAmounts(
                normal.withCountsOf(other.normal), shift.withCountsOf(other.shift), ctrl.withCountsOf(other.ctrl));
    }

    public KeyAmounts with(Key key, Amounts amounts) {
        return new KeyAmounts(
                key == Key.NORMAL ? amounts : normal,
                key == Key.SHIFT ? amounts : shift,
                key == Key.CTRL ? amounts : ctrl);
    }
}
