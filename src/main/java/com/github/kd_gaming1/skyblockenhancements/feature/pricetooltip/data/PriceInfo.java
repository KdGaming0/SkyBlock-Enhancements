package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bazaar;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bin;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.ItemInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;

/**
 * What is known about one item. Prices are null or 0 if it has none.
 *
 * @param amount how many items the stack stands for
 * @param maxStack how many of them fit in one slot
 * @param motes what the Motes Grubber pays without any burgers. 0 outside the Rift, where nobody buys it for Motes.
 * @param george what George pays for a pet
 */
public record PriceInfo(
        long amount,
        int maxStack,
        boolean pet,
        Bazaar bazaar,
        double npc,
        double motes,
        Bin bin,
        Bin level100,
        double george,
        Stars stars,
        Age bazaarAge,
        Age binAge) {

    /** How long ago a price list was last known to be current. {@code outdated} if it could not be updated. */
    public record Age(long minutes, boolean outdated) {

        public static final Age NEW = new Age(0, false);

        /** {@code now} is in milliseconds since 1970. */
        public static Age of(PriceSource<?> source, long now) {
            return new Age(Math.max(0, (now - source.checkedAt()) / 60_000), source.isOutdated());
        }
    }

    /** What the next star and all missing ones cost, or 0 if that is not known. {@code left} is at least 1. */
    public record Stars(double next, double all, int left) {}

    public static PriceInfo of(
            PriceKey key, long amount, int maxStack, boolean inRift, PriceData data, long now) {
        ItemInfo item = data.item(key);
        return new PriceInfo(
                amount, maxStack, key.pet(), data.bazaar(key),
                item != null ? item.npc() : 0,
                item != null && inRift ? item.motes() : 0,
                data.bin(key), data.binLevel100(key), data.george(key), data.stars(key),
                Age.of(data.bazaar(), now), Age.of(data.bins(), now));
    }

    /**
     * How many items a full stack has, or 1 if that makes no sense. Items that are only sold one at a time in auctions
     * have none, even if they look like a head, which the game would stack.
     */
    public int fullStack() {
        return amount > 1 || bazaar != null || bin == null && !pet ? maxStack : 1;
    }

    /** Whether there is something to say in this line. {@link PriceLine#AGE} depends on the other lines. */
    public boolean has(PriceLine line) {
        return switch (line) {
            case BAZAAR_BUY, BAZAAR_SELL, NPC_SELL, MOTES_SELL, LOWEST_BIN, LOWEST_BIN_LEVEL_100, AVERAGE_7D,
                    AVERAGE_30D, GEORGE -> priceOf(line) > 0;
            case SPREAD -> bazaar != null && bazaar.buy() > 0 && bazaar.sell() > 0;
            case VOLUME -> bazaar != null;
            case TREND -> bin != null && bin.average7d() > 0 && bin.average30d() > 0;
            case NEXT_STAR -> stars != null && stars.next() > 0;
            case ALL_STARS -> stars != null && stars.all() > 0;
            case AGE -> bazaar != null || bin != null || level100 != null || stars != null;
        };
    }

    /** For one item, or 0 if there is none or the line is about something else. */
    public double priceOf(PriceLine line) {
        return switch (line) {
            case BAZAAR_BUY -> bazaar != null ? bazaar.buy() : 0;
            case BAZAAR_SELL -> bazaar != null ? bazaar.sell() : 0;
            case NPC_SELL -> npc;
            case MOTES_SELL -> motes;
            case LOWEST_BIN -> bin != null ? bin.price() : 0;
            case LOWEST_BIN_LEVEL_100 -> level100 != null ? level100.price() : 0;
            case AVERAGE_7D -> bin != null ? bin.average7d() : 0;
            case AVERAGE_30D -> bin != null ? bin.average30d() : 0;
            case GEORGE -> george;
            case SPREAD, VOLUME, TREND, NEXT_STAR, ALL_STARS, AGE -> 0;
        };
    }
}
