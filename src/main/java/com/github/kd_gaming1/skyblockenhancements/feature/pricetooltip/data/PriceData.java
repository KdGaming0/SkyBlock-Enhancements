package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo.Stars;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bazaar;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bin;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.ItemInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine.Source;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.StreamParser;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * The price lists. Whole lists are downloaded, so no server learns which items a player looks at.
 *
 * <p>Use it on the client thread only.
 */
public record PriceData(
        PriceSource<Map<String, Bazaar>> bazaar,
        PriceSource<Map<String, Bin>> bins,
        PriceSource<Map<String, ItemInfo>> items,
        PriceSource<Map<String, Double>> george,
        PriceSource<Map<String, String>> shards) {

    private static final List<Source> SOURCES = List.of(Source.BAZAAR, Source.BINS, Source.NPC, Source.GEORGE);

    private static final String BAZAAR_URL = "https://api.hypixel.net/v2/skyblock/bazaar";
    private static final String BIN_URL = "https://scamscreener.creepans.net/api/v2/lowestbin";
    private static final String ITEMS_URL = "https://api.hypixel.net/v2/resources/skyblock/items";
    private static final String NEU_URL =
            "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/constants/";
    /** Made from the Hypixel SkyBlock Wiki, whose license does not allow it to be a part of the mod. */
    private static final String GEORGE_URL = NEU_URL + "george.json";
    private static final String SHARDS_URL = NEU_URL + "attribute_shards.json";

    public static PriceData create(Path folder, Executor clientThread) {
        return new PriceData(
                source("Bazaar", BAZAAR_URL, (reader, _) -> PriceLists.readBazaar(reader),
                        PriceSource.Store.none(), Duration.ofMinutes(5), clientThread),
                source("lowest BIN", BIN_URL, (reader, _) -> PriceLists.readBins(reader),
                        PriceSource.Store.none(), Duration.ofMinutes(10), clientThread),
                source("item", ITEMS_URL, (reader, _) -> PriceLists.readItems(reader),
                        new PriceFile<>(folder.resolve("item_prices.json"), ItemInfo.class),
                        Duration.ofDays(1), clientThread),
                source("George", GEORGE_URL, (reader, _) -> PriceLists.readGeorge(reader),
                        new PriceFile<>(folder.resolve("george_prices.json"), Double.class),
                        Duration.ofDays(1), clientThread),
                source("shard", SHARDS_URL, (reader, _) -> PriceLists.readShards(reader),
                        new PriceFile<>(folder.resolve("shard_products.json"), String.class),
                        Duration.ofDays(1), clientThread));
    }

    private static <T> PriceSource<T> source(
            String name,
            String url,
            StreamParser<T> parser,
            PriceSource.Store<T> store,
            Duration interval,
            Executor clientThread) {
        return new PriceSource<>(
                name,
                saved -> HttpFetcher.fetchStream(url, saved, parser),
                store,
                interval,
                CompletableFuture::runAsync,
                clientThread,
                System::currentTimeMillis);
    }

    /** Only downloads what is shown. */
    public void refreshIfDue(PriceStyle style) {
        for (Source source : SOURCES) {
            if (style.uses(source)) {
                of(source).refreshIfDue();
            }
        }
        if (style.uses(Source.BAZAAR)) {
            shards.refreshIfDue();
        }
    }

    /** Whether a list that should be shown and could have a price for this item could not be downloaded. */
    public boolean isUnavailable(PriceStyle style, PriceKey key) {
        return SOURCES.stream().anyMatch(source -> style.uses(source) && isUnavailable(source, key));
    }

    private boolean isUnavailable(Source source, PriceKey key) {
        boolean canHavePrice = switch (source) {
            case BAZAAR -> key.bazaar() != null || key.shard() != null;
            case BINS -> key.auction() != null;
            case NPC -> key.bazaar() != null;
            case GEORGE -> key.pet();
            case NONE -> false;
        };
        boolean needsShards = source == Source.BAZAAR && key.shard() != null;
        return canHavePrice && (of(source).isUnavailable() || needsShards && shards.isUnavailable());
    }

    private PriceSource<?> of(Source source) {
        return switch (source) {
            case BAZAAR -> bazaar;
            case BINS -> bins;
            case NPC -> items;
            case GEORGE -> george;
            case NONE -> throw new IllegalArgumentException("There is no list for this");
        };
    }

    /** Changes whenever any of the lists does. */
    public int revision() {
        return bazaar.revision() + bins.revision() + items.revision() + george.revision() + shards.revision();
    }

    Bazaar bazaar(PriceKey key) {
        return find(bazaar, key.shard() != null ? find(shards, key.shard()) : key.bazaar());
    }

    Bin bin(PriceKey key) {
        return find(bins, key.auction());
    }

    /** Null for anything but a pet, and if no pet at level 100 is for sale. */
    Bin binLevel100(PriceKey key) {
        return key.pet() ? find(bins, key.auctionLevel100()) : null;
    }

    /** Null if the item list says nothing about it. */
    ItemInfo item(PriceKey key) {
        return find(items, key.bazaar());
    }

    /** What George pays for a pet, or 0 if he does not buy it. */
    double george(PriceKey key) {
        Double price = key.pet() ? find(george, key.auction()) : null;
        return price != null ? price : 0;
    }

    /** What the stars that the item does not have yet cost, or null if there are none. */
    Stars stars(PriceKey key) {
        ItemInfo item = item(key);
        if (item == null || key.stars() >= item.stars().size() || item.needsConversion() && !key.dungeonItem()) {
            return null;
        }
        List<Map<String, Integer>> missing = item.stars().subList(key.stars(), item.stars().size());
        double all = 0;
        for (Map<String, Integer> star : missing) {
            double cost = costOf(star);
            if (cost == 0) {
                all = 0;
                break;
            }
            all += cost;
        }
        return new Stars(costOf(missing.getFirst()), all, missing.size());
    }

    /** What these products cost on the Bazaar, or 0 if one of them has no price. */
    private double costOf(Map<String, Integer> products) {
        double cost = 0;
        for (Map.Entry<String, Integer> product : products.entrySet()) {
            Bazaar price = find(bazaar, product.getKey());
            if (price == null || price.buy() <= 0) {
                return 0;
            }
            cost += price.buy() * product.getValue();
        }
        return cost;
    }

    /** Null if there is no list yet, or nothing in it. {@code id} can be null. */
    private static <T> T find(PriceSource<Map<String, T>> source, String id) {
        Map<String, T> prices = source.value();
        return prices != null && id != null ? prices.get(id) : null;
    }
}
