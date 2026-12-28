package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo.Stars;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bazaar;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bin;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.ItemInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.StarCostMap;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine.Source;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.StreamParser;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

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

    private static final String BAZAAR_SERVER = URI.create(BAZAAR_URL).getHost();
    private static final String BIN_SERVER = URI.create(BIN_URL).getHost();
    private static final String ITEMS_SERVER = URI.create(ITEMS_URL).getHost();
    private static final String NEU_SERVER = URI.create(NEU_URL).getHost();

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

    /**
     * Lazy, bounded daemon pool (max 2 threads, 30s idle exit) so blocking HTTP/disk/JSON-parse work
     * neither starves {@code ForkJoinPool.commonPool()} nor parses 5 multi-MB payloads simultaneously.
     */
    private static final class FetchExecutorHolder {
        static final ThreadPoolExecutor INSTANCE = create();

        private static ThreadPoolExecutor create() {
            ThreadPoolExecutor pool = new ThreadPoolExecutor(
                    2,
                    2,
                    30,
                    TimeUnit.SECONDS,
                    new LinkedBlockingQueue<>(),
                    runnable -> {
                        Thread thread = new Thread(runnable, "SkyblockEnhancements-PriceFetch");
                        thread.setDaemon(true);
                        return thread;
                    });
            pool.allowCoreThreadTimeOut(true);
            return pool;
        }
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
                task -> FetchExecutorHolder.INSTANCE.execute(task),
                clientThread,
                System::currentTimeMillis);
    }

    /** Only downloads what is shown. */
    public void refreshIfDue(PriceStyle style) {
        // The lists saved on disk go first, so that they do not wait for the large downloads.
        if (items.isDue() && style.uses(Source.NPC)) {
            items.refreshIfDue();
        }
        if (george.isDue() && style.uses(Source.GEORGE)) {
            george.refreshIfDue();
        }
        if (shards.isDue() && style.uses(Source.BAZAAR)) {
            shards.refreshIfDue();
        }
        if (bazaar.isDue() && style.uses(Source.BAZAAR)) {
            bazaar.refreshIfDue();
        }
        if (bins.isDue() && style.uses(Source.BINS)) {
            bins.refreshIfDue();
        }
    }

    /** Fast hot-path overload reusing a single timestamp so stationary frames pay zero clock calls. */
    public void refreshIfDue(PriceStyle style, long now) {
        // The lists saved on disk go first, so that they do not wait for the large downloads.
        if (items.isDue(now) && style.uses(Source.NPC)) {
            items.refreshIfDue(now);
        }
        if (george.isDue(now) && style.uses(Source.GEORGE)) {
            george.refreshIfDue(now);
        }
        if (shards.isDue(now) && style.uses(Source.BAZAAR)) {
            shards.refreshIfDue(now);
        }
        if (bazaar.isDue(now) && style.uses(Source.BAZAAR)) {
            bazaar.refreshIfDue(now);
        }
        if (bins.isDue(now) && style.uses(Source.BINS)) {
            bins.refreshIfDue(now);
        }
    }

    /** Releases all in-memory price snapshots (when disabling). */
    public void clearAll() {
        bazaar.clear();
        bins.clear();
        items.clear();
        george.clear();
        shards.clear();
    }

    /** Releases snapshots for price lists that are no longer used by {@code style}. */
    public void evictUnused(PriceStyle style) {
        if (!style.uses(Source.BAZAAR)) {
            bazaar.clear();
            shards.clear();
        }
        if (!style.uses(Source.BINS)) {
            bins.clear();
        }
        if (!style.uses(Source.NPC)) {
            items.clear();
        }
        if (!style.uses(Source.GEORGE)) {
            george.clear();
        }
    }

    /** Whether a list that should be shown and could have a price for this item is still on its way. */
    public boolean isLoading(PriceStyle style, PriceKey key) {
        for (Source source : SOURCES) {
            if (canHavePrice(source, key)
                    && (of(source).isLoading() || needsShards(source, key) && shards.isLoading())
                    && style.uses(source)) {
                return true;
            }
        }
        return false;
    }

    /** The servers of the lists that should be shown and could have a price for this item, but did not download. */
    public List<String> unavailableServers(PriceStyle style, PriceKey key) {
        Set<String> servers = new LinkedHashSet<>();
        for (Source source : SOURCES) {
            if (!canHavePrice(source, key) || !style.uses(source)) {
                continue;
            }
            if (of(source).isUnavailable()) {
                servers.add(serverOf(source));
            }
            if (needsShards(source, key) && shards.isUnavailable()) {
                servers.add(NEU_SERVER);
            }
        }
        return List.copyOf(servers);
    }

    private static boolean canHavePrice(Source source, PriceKey key) {
        return switch (source) {
            case BAZAAR -> key.bazaar() != null || key.shard() != null;
            case BINS -> key.auction() != null;
            case NPC -> key.bazaar() != null;
            case GEORGE -> key.pet();
            case NONE -> false;
        };
    }

    private static boolean needsShards(Source source, PriceKey key) {
        return source == Source.BAZAAR && key.shard() != null;
    }

    private static String serverOf(Source source) {
        return switch (source) {
            case BAZAAR -> BAZAAR_SERVER;
            case BINS -> BIN_SERVER;
            case NPC -> ITEMS_SERVER;
            case GEORGE -> NEU_SERVER;
            case NONE -> throw new IllegalArgumentException("There is no list for this");
        };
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

    /**
     * Whether {@code id} might need a dungeon-conversion check from lore. Returns {@code true} before
     * the item list has loaded so cached keys stay accurate once it arrives.
     */
    boolean mayNeedConversion(String id) {
        Map<String, ItemInfo> map = items.value();
        if (map == null) {
            return true;
        }
        ItemInfo info = map.get(id);
        return info != null && info.needsConversion();
    }

    /** What George pays for a pet, or 0 if he does not buy it. */
    double george(PriceKey key) {
        if (!key.pet() || key.auction() == null) {
            return 0;
        }
        Map<String, Double> prices = george.value();
        if (prices == null) {
            return 0;
        }
        if (prices instanceof Object2DoubleMap<String> fast) {
            return fast.getOrDefault(key.auction(), 0.0);
        }
        Double price = prices.get(key.auction());
        return price != null ? price : 0;
    }

    /** What the stars that the item does not have yet cost, or null if there are none. */
    Stars stars(PriceKey key) {
        ItemInfo item = item(key);
        if (item == null || key.stars() >= item.stars().size() || item.needsConversion() && !key.dungeonItem()) {
            return null;
        }
        Map<String, Bazaar> bz = bazaar.value();
        if (bz == null) {
            return new Stars(0, 0, item.stars().size() - key.stars());
        }
        List<Map<String, Integer>> allStars = item.stars();
        int totalStars = allStars.size();
        int start = key.stars();
        double firstCost = costOf(allStars.get(start), bz);
        double all = firstCost;
        if (all > 0) {
            for (int i = start + 1; i < totalStars; i++) {
                double cost = costOf(allStars.get(i), bz);
                if (cost == 0) {
                    all = 0;
                    break;
                }
                all += cost;
            }
        }
        return new Stars(firstCost, all, totalStars - start);
    }

    /** What these products cost on the Bazaar, or 0 if one of them has no price. */
    private static double costOf(Map<String, Integer> products, Map<String, Bazaar> bz) {
        if (products instanceof StarCostMap compact) {
            return compact.costIn(bz);
        }
        double cost = 0;
        for (Map.Entry<String, Integer> product : products.entrySet()) {
            Bazaar price = bz.get(product.getKey());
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
