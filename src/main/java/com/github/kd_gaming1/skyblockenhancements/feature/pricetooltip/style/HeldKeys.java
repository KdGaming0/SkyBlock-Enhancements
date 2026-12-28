package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.KeyAmounts.Key;
import net.minecraft.client.Minecraft;

/** Which keys are held. Shift can show and hide lines, and both can change the {@link Amounts} of a price. */
public record HeldKeys(boolean shift, boolean ctrl) {

    public static final HeldKeys NONE = new HeldKeys(false, false);
    public static final HeldKeys SHIFT = new HeldKeys(true, false);
    public static final HeldKeys CTRL = new HeldKeys(false, true);
    public static final HeldKeys BOTH = new HeldKeys(true, true);

    public static HeldKeys of(boolean shift, boolean ctrl) {
        return shift ? (ctrl ? BOTH : SHIFT) : (ctrl ? CTRL : NONE);
    }

    public static HeldKeys current(Minecraft client) {
        return of(client.hasShiftDown(), client.hasControlDown());
    }

    /** The one that decides the amounts. With both, that is Ctrl, so the lines of Shift can have them too. */
    Key forAmounts() {
        return ctrl ? Key.CTRL : shift ? Key.SHIFT : Key.NORMAL;
    }
}
