package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * Every line there is, in the order they start in: what the market pays, then what NPCs pay, then the details for
 * Shift, so that the lines above them stay where they are. The names are saved, so do not rename them.
 */
public enum PriceLine {
    BAZAAR_BUY("Bazaar Buy", Show.ALWAYS, Source.BAZAAR, true),
    BAZAAR_SELL("Bazaar Sell", Show.ALWAYS, Source.BAZAAR, true),
    LOWEST_BIN("Lowest BIN", Show.ALWAYS, Source.BINS, true),
    AVERAGE_7D("7-Day Average", Show.ALWAYS, Source.BINS, true),
    LOWEST_BIN_LEVEL_100("Lowest BIN (Lvl 100)", Show.ALWAYS, Source.BINS, true),
    NPC_SELL("NPC Sell", Show.ALWAYS, Source.NPC, true),
    MOTES_SELL("Motes Sell", Show.ALWAYS, Source.NPC, true),
    SPREAD("Bazaar Spread", Show.ON_SHIFT, Source.BAZAAR, false),
    VOLUME("Weekly Volume", Show.ON_SHIFT, Source.BAZAAR, false),
    AVERAGE_30D("30-Day Average", Show.ON_SHIFT, Source.BINS, true),
    TREND("Price Trend", Show.ON_SHIFT, Source.BINS, false),
    GEORGE("George", Show.ON_SHIFT, Source.GEORGE, true),
    NEXT_STAR("Next Star", Show.ON_SHIFT, Source.BAZAAR, false),
    ALL_STARS("All Stars", Show.ON_SHIFT, Source.BAZAAR, false),
    AGE("Prices Last Updated", Show.NEVER, Source.NONE, false);

    /** The price list a line needs. Star costs also need {@link #NPC}, see {@link #needs}. */
    public enum Source {
        BAZAAR,
        BINS,
        /** Hypixel's item list, with what NPCs pay and what stars cost. */
        NPC,
        GEORGE,
        /** Only says something about the other lines. */
        NONE
    }

    public final Show defaultShow;
    public final Source source;
    /** Whether it is about one item, so that there can be a total for more of them. */
    public final boolean isPrice;
    /** Cached default {@link PriceStyle.LineStyle} so lookups never allocate. */
    final PriceStyle.LineStyle defaultStyle;
    private final Component title;

    static final PriceLine[] ALL = values();

    PriceLine(String title, Show defaultShow, Source source, boolean isPrice) {
        this.title = Component.translatableWithFallback(
                "skyblock_enhancements.price_tooltip.line." + name().toLowerCase(Locale.ROOT), title);
        this.defaultShow = defaultShow;
        this.source = source;
        this.isPrice = isPrice;
        this.defaultStyle = new PriceStyle.LineStyle(defaultShow, "", null, null, null, null);
    }

    /** Whether a part of it, such as the total of a stack, has the look for totals. */
    public boolean hasTotalLook() {
        return isPrice || this == SPREAD || this == ALL_STARS;
    }

    /** Whether it has nothing to show without this list. */
    boolean needs(Source list) {
        return source == list || list == Source.NPC && (this == NEXT_STAR || this == ALL_STARS);
    }

    public Component title() {
        return title;
    }
}
