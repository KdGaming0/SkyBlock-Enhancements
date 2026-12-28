package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Extra;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Look;

/** The ready-made looks. They change how lines look, but not which ones there are or what they say. */
public enum PriceLookPreset {
    COLOR(TextLook.of(0xFFFFFF), TextLook.of(PriceStyle.GOLD), PriceStyle.GRAY, false, "◆", ":", "", false, true),
    GOLD(TextLook.of(PriceStyle.GOLD), TextLook.of(PriceStyle.YELLOW), PriceStyle.GRAY, false, "", ":", "", false, false),
    BOLD(
            TextLook.of(PriceStyle.YELLOW).withBold(true), TextLook.of(PriceStyle.GOLD).withBold(true),
            PriceStyle.GRAY, false, "", ":", " coins", false, false),
    CLASSIC(TextLook.of(PriceStyle.GRAY), TextLook.of(PriceStyle.GOLD), 0x777777, false, "", ":", " coins", false, false),
    PLAIN(TextLook.of(PriceStyle.GRAY), TextLook.of(0xFFFFFF), 0x777777, false, "", ":", "", false, false),
    MINT(TextLook.of(PriceStyle.GRAY), TextLook.of(0x55FF55), 0x777777, false, "›", ":", "", false, false),
    AQUA(TextLook.of(0x55FFFF), TextLook.of(0xFFFFFF), PriceStyle.GRAY, false, "", " »", "", false, false),
    TABLE(TextLook.of(PriceStyle.GRAY), TextLook.of(PriceStyle.GOLD), PriceStyle.GRAY, true, "", "", "", true, false),
    LEDGER(TextLook.of(0xFFFFFF), TextLook.of(PriceStyle.GOLD), PriceStyle.GRAY, true, "", "", "", false, true);

    private final Look look;

    PriceLookPreset(
            TextLook label, TextLook price, int total, boolean columns,
            String symbol, String afterLabel, String unit, boolean heading, boolean labelsByKind) {
        look = new Look(
                label, price, TextLook.of(total), columns, symbol, afterLabel, unit,
                new Extra(heading, "", TextLook.of(PriceStyle.GOLD).withBold(true)), true, labelsByKind,
                LabelColors.DEFAULT);
    }

    public Look look() {
        return look;
    }

    /** Also replaces the colors and formatting of single lines, or the look would only be there in part. */
    public PriceStyle applyTo(PriceStyle style) {
        return style.withLook(lookFor(style)).withoutOwnLooks();
    }

    /** The text of the heading is not part of the look, so it stays. */
    private Look lookFor(PriceStyle style) {
        return look.withHeading(look.heading().withText(style.look().heading().text()));
    }

    /** The look this style has, or null if something was changed since. */
    public static PriceLookPreset of(PriceStyle style) {
        if (!style.withoutOwnLooks().equals(style)) {
            return null;
        }
        for (PriceLookPreset preset : values()) {
            if (preset.lookFor(style).equals(style.look())) {
                return preset;
            }
        }
        return null;
    }
}
