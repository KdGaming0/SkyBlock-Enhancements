package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine.Source;

/** The colors of labels that show where their price is from. They have no opacity. */
public record LabelColors(int bazaar, int auction, int npc) {

    public static final LabelColors DEFAULT = new LabelColors(0x55FFFF, 0xFF55FF, 0x55FF55);

    public LabelColors {
        bazaar &= 0xFFFFFF;
        auction &= 0xFFFFFF;
        npc &= 0xFFFFFF;
    }

    int of(Source source) {
        return switch (source) {
            case BAZAAR -> bazaar;
            case BINS -> auction;
            case NPC, GEORGE -> npc;
            case NONE -> PriceStyle.GRAY;
        };
    }

    public LabelColors withBazaar(int bazaar) {
        return new LabelColors(bazaar, auction, npc);
    }

    public LabelColors withAuction(int auction) {
        return new LabelColors(bazaar, auction, npc);
    }

    public LabelColors withNpc(int npc) {
        return new LabelColors(bazaar, auction, npc);
    }
}
