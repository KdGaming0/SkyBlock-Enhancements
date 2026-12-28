package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.io.IOException;
import java.io.Reader;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

/** Reads the price lists as they download, since Hypixel's are several megabytes. */
public final class PriceLists {

    /** What a player pays or gets right now for one item, or 0 without orders, and the items traded in a week. */
    public record Bazaar(double buy, double sell, long boughtWeekly, long soldWeekly) {}

    /** The cheapest auction, for one item. The averages are 0 if there are none. */
    public record Bin(double price, double average7d, double average30d) {}

    /**
     * What Hypixel's item list says about one item. {@code npc} and {@code motes} are 0 if nobody buys it.
     *
     * @param stars what each star costs, as amounts of Bazaar products. Without the ones above the fifth of dungeon
     *     items, which are not in the list.
     * @param needsConversion whether it can only get stars after it was made a dungeon item
     */
    public record ItemInfo(double npc, double motes, List<Map<String, Integer>> stars, boolean needsConversion) {

        public ItemInfo {
            if (stars == null || stars.isEmpty()) {
                stars = List.of();
            } else if (!allCompact(stars)) {
                List<Map<String, Integer>> compact = new ArrayList<>(stars.size());
                for (int i = 0, size = stars.size(); i < size; i++) {
                    compact.add(compactStarCost(stars.get(i)));
                }
                stars = List.copyOf(compact);
            } else {
                stars = List.copyOf(stars);
            }
        }

        private static boolean allCompact(List<Map<String, Integer>> list) {
            for (int i = 0, size = list.size(); i < size; i++) {
                if (!(list.get(i) instanceof StarCostMap)) {
                    return false;
                }
            }
            return true;
        }
    }

    /** Not a Bazaar product, so that whatever costs it has no price. */
    private static final String UNKNOWN_COST = "?";
    private static final String ATTRIBUTE_PREFIX = "ATTRIBUTE_SHARD_";

    private static final int BAZAAR_INITIAL_CAPACITY = 2_048;
    private static final int BINS_INITIAL_CAPACITY = 12_000;
    private static final int ITEMS_INITIAL_CAPACITY = 4_500;
    private static final int GEORGE_INITIAL_CAPACITY = 400;
    private static final int SHARDS_INITIAL_CAPACITY = 400;

    @FunctionalInterface
    private interface ValueReader<T> {
        /** Null to leave the entry out. */
        T read(JsonReader in) throws IOException;
    }

    private PriceLists() {}

    static Map<String, Bazaar> readBazaar(Reader reader) throws IOException {
        return readMap(reader, "products", BAZAAR_INITIAL_CAPACITY, PriceLists::readBazaarProduct);
    }

    static Map<String, Bin> readBins(Reader reader) throws IOException {
        CompactBinMap.Builder builder = new CompactBinMap.Builder(BINS_INITIAL_CAPACITY);
        JsonReader in = new JsonReader(reader);
        in.beginObject();
        while (in.hasNext()) {
            if (in.nextName().equals("products")) {
                in.beginObject();
                while (in.hasNext()) {
                    String id = in.nextName();
                    readBinInto(in, id, builder);
                }
                in.endObject();
            } else {
                in.skipValue();
            }
        }
        in.endObject();
        CompactBinMap bins = builder.build();
        if (bins.isEmpty()) {
            throw new IOException("There are no prices in the list");
        }
        return bins;
    }

    /** What George pays, by the names that pets have in the auction list. */
    static Map<String, Double> readGeorge(Reader reader) throws IOException {
        Object2DoubleOpenHashMap<String> entries = new Object2DoubleOpenHashMap<>(GEORGE_INITIAL_CAPACITY);
        entries.defaultReturnValue(0.0);
        JsonReader in = new JsonReader(reader);
        in.beginObject();
        while (in.hasNext()) {
            if (in.nextName().equals("prices")) {
                in.beginObject();
                while (in.hasNext()) {
                    String id = in.nextName();
                    double price = readNumber(in);
                    if (price > 0) {
                        entries.put(id, price);
                    }
                }
                in.endObject();
            } else {
                in.skipValue();
            }
        }
        in.endObject();
        if (entries.isEmpty()) {
            throw new IOException("There are no prices in the list");
        }
        entries.trim();
        return entries;
    }

    static Map<String, ItemInfo> readItems(Reader reader) throws IOException {
        HashMap<String, String> pool = new HashMap<>(256);
        StarLists starLists = new StarLists();
        return readArray(
                reader, "items", ITEMS_INITIAL_CAPACITY, (in, entries) -> readItem(in, entries, pool, starLists));
    }

    /**
     * The Bazaar product of every shard, by the attribute in its item data and by its name in menus. These cannot be
     * confused, since attributes are in capital letters.
     */
    static Map<String, String> readShards(Reader reader) throws IOException {
        return readArray(reader, "attributes", SHARDS_INITIAL_CAPACITY, PriceLists::readShard);
    }

    private static void readShard(JsonReader in, Map<String, String> products) throws IOException {
        String product = "";
        String name = "";
        String attribute = "";
        in.beginObject();
        while (in.hasNext()) {
            switch (in.nextName()) {
                case "bazaarName" -> product = in.nextString();
                case "displayName" -> name = in.nextString();
                case "internalName" -> attribute = in.nextString();
                default -> in.skipValue();
            }
        }
        in.endObject();
        if (product.isEmpty()) {
            return; // It is not sold there.
        }
        if (!name.isEmpty()) {
            products.put(name, product);
        }
        int level = attribute.indexOf(';');
        if (attribute.startsWith(ATTRIBUTE_PREFIX) && level > 0) {
            products.put(attribute.substring(ATTRIBUTE_PREFIX.length(), level), product);
        }
    }

    private static void readItem(
            JsonReader in, Map<String, ItemInfo> items, HashMap<String, String> pool, StarLists starLists)
            throws IOException {
        String id = null;
        double npc = 0;
        double motes = 0;
        List<Map<String, Integer>> stars = List.of();
        boolean needsConversion = false;
        in.beginObject();
        while (in.hasNext()) {
            switch (in.nextName()) {
                case "id" -> id = in.nextString();
                case "npc_sell_price" -> npc = readNumber(in);
                case "motes_sell_price" -> motes = readNumber(in);
                case "upgrade_costs" -> stars = starLists.share(readStars(in, pool));
                case "dungeon_item_conversion_cost" -> {
                    needsConversion = true;
                    in.skipValue();
                }
                default -> in.skipValue();
            }
        }
        in.endObject();
        if (id != null && (npc > 0 || motes > 0 || !stars.isEmpty())) {
            items.put(id, new ItemInfo(npc, motes, stars, needsConversion));
        }
    }

    private static List<Map<String, Integer>> readStars(JsonReader in, HashMap<String, String> pool)
            throws IOException {
        List<Map<String, Integer>> stars = new ArrayList<>(5);
        in.beginArray();
        while (in.hasNext()) {
            String firstProduct = null;
            int firstAmount = 0;
            String[] products = null;
            int[] amounts = null;
            int size = 0;
            in.beginArray();
            while (in.hasNext()) {
                String product = UNKNOWN_COST;
                int amount = 0;
                in.beginObject();
                while (in.hasNext()) {
                    switch (in.nextName()) {
                        case "essence_type" -> product = internEssence(in.nextString(), pool);
                        case "item_id" -> product = internProduct(in.nextString(), pool);
                        case "amount" -> amount = (int) readNumber(in);
                        default -> in.skipValue();
                    }
                }
                in.endObject();
                if (size == 0) {
                    firstProduct = product;
                    firstAmount = amount;
                    size = 1;
                } else if (size == 1 && firstProduct.equals(product)) {
                    firstAmount += amount;
                } else {
                    if (products == null) {
                        products = new String[4];
                        amounts = new int[4];
                        products[0] = firstProduct;
                        amounts[0] = firstAmount;
                    }
                    int existing = -1;
                    for (int i = 0; i < size; i++) {
                        if (products[i].equals(product)) {
                            existing = i;
                            break;
                        }
                    }
                    if (existing >= 0) {
                        amounts[existing] += amount;
                    } else {
                        if (size == products.length) {
                            products = Arrays.copyOf(products, size * 2);
                            amounts = Arrays.copyOf(amounts, size * 2);
                        }
                        products[size] = product;
                        amounts[size] = amount;
                        size++;
                    }
                }
            }
            in.endArray();
            if (size == 0) {
                stars.add(EmptyStarCost.INSTANCE);
            } else if (size == 1) {
                stars.add(new SingleStarCost(firstProduct, firstAmount));
            } else {
                stars.add(new MultiStarCost(
                        size == products.length ? products : Arrays.copyOf(products, size),
                        size == amounts.length ? amounts : Arrays.copyOf(amounts, size)));
            }
        }
        in.endArray();
        return stars.isEmpty() ? List.of() : List.copyOf(stars);
    }

    /** Keeps one copy of equal star costs while a list is read. Many items, such as whole armor sets, have the same. */
    static final class StarLists {
        private final Map<List<Map<String, Integer>>, List<Map<String, Integer>>> known = new HashMap<>();

        List<Map<String, Integer>> share(List<Map<String, Integer>> stars) {
            List<Map<String, Integer>> same = known.putIfAbsent(stars, stars);
            return same != null ? same : stars;
        }
    }

    static String internProduct(String product, HashMap<String, String> pool) {
        String known = switch (product) {
            case UNKNOWN_COST -> UNKNOWN_COST;
            case "ESSENCE_WITHER" -> "ESSENCE_WITHER";
            case "ESSENCE_UNDEAD" -> "ESSENCE_UNDEAD";
            case "ESSENCE_DRAGON" -> "ESSENCE_DRAGON";
            case "ESSENCE_GOLD" -> "ESSENCE_GOLD";
            case "ESSENCE_DIAMOND" -> "ESSENCE_DIAMOND";
            case "ESSENCE_ICE" -> "ESSENCE_ICE";
            case "ESSENCE_SPIDER" -> "ESSENCE_SPIDER";
            case "ESSENCE_CRIMSON" -> "ESSENCE_CRIMSON";
            default -> null;
        };
        if (known != null) {
            return known;
        }
        String existing = pool.putIfAbsent(product, product);
        return existing != null ? existing : product;
    }

    private static String internEssence(String essenceType, HashMap<String, String> pool) {
        return switch (essenceType) {
            case "WITHER" -> "ESSENCE_WITHER";
            case "UNDEAD" -> "ESSENCE_UNDEAD";
            case "DRAGON" -> "ESSENCE_DRAGON";
            case "GOLD" -> "ESSENCE_GOLD";
            case "DIAMOND" -> "ESSENCE_DIAMOND";
            case "ICE" -> "ESSENCE_ICE";
            case "SPIDER" -> "ESSENCE_SPIDER";
            case "CRIMSON" -> "ESSENCE_CRIMSON";
            default -> internProduct("ESSENCE_" + essenceType, pool);
        };
    }

    static StarCostMap compactStarCost(Map<String, Integer> map) {
        if (map instanceof StarCostMap compact) {
            return compact;
        }
        Objects.requireNonNull(map, "star cost map");
        int size = map.size();
        if (size == 0) {
            return EmptyStarCost.INSTANCE;
        }
        if (size == 1) {
            Map.Entry<String, Integer> e = map.entrySet().iterator().next();
            return new SingleStarCost(Objects.requireNonNull(e.getKey()), Objects.requireNonNull(e.getValue()));
        }
        String[] products = new String[size];
        int[] amounts = new int[size];
        int i = 0;
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            products[i] = Objects.requireNonNull(e.getKey());
            amounts[i] = Objects.requireNonNull(e.getValue());
            i++;
        }
        return new MultiStarCost(products, amounts);
    }

    @FunctionalInterface
    private interface EntryReader<T> {
        /** Adds nothing to leave it out. */
        void read(JsonReader in, Map<String, T> entries) throws IOException;
    }

    /** Reads the array with this name, and skips everything else. */
    private static <T> Map<String, T> readArray(
            Reader reader, String name, int initialCapacity, EntryReader<T> entryReader) throws IOException {
        return readSection(reader, name, initialCapacity, (in, entries) -> {
            in.beginArray();
            while (in.hasNext()) {
                entryReader.read(in, entries);
            }
            in.endArray();
        });
    }

    /** Reads the object with this name, and skips everything else. */
    private static <T> Map<String, T> readMap(
            Reader reader, String name, int initialCapacity, ValueReader<T> values) throws IOException {
        return readSection(reader, name, initialCapacity, (in, entries) -> {
            in.beginObject();
            while (in.hasNext()) {
                String id = in.nextName();
                T value = values.read(in);
                if (value != null) {
                    entries.put(id, value);
                }
            }
            in.endObject();
        });
    }

    private static <T> Map<String, T> readSection(
            Reader reader, String name, int initialCapacity, EntryReader<T> section) throws IOException {
        Object2ObjectOpenHashMap<String, T> entries = new Object2ObjectOpenHashMap<>(initialCapacity);
        JsonReader in = new JsonReader(reader);
        in.beginObject();
        while (in.hasNext()) {
            if (in.nextName().equals(name)) {
                section.read(in, entries);
            } else {
                in.skipValue();
            }
        }
        in.endObject();
        if (entries.isEmpty()) {
            throw new IOException("There are no prices in the list");
        }
        entries.trim();
        return entries;
    }

    /**
     * Hypixel's names are from the side of the orders: a player who buys pays the first of {@code buy_summary}.
     * The prices in {@code quick_status} are averages over many orders, and can be far from it.
     */
    private static Bazaar readBazaarProduct(JsonReader in) throws IOException {
        double buy = 0;
        double sell = 0;
        long bought = 0;
        long sold = 0;
        in.beginObject();
        while (in.hasNext()) {
            switch (in.nextName()) {
                case "buy_summary" -> buy = readFirstOrder(in);
                case "sell_summary" -> sell = readFirstOrder(in);
                case "quick_status" -> {
                    in.beginObject();
                    while (in.hasNext()) {
                        switch (in.nextName()) {
                            case "buyMovingWeek" -> bought = (long) readNumber(in);
                            case "sellMovingWeek" -> sold = (long) readNumber(in);
                            default -> in.skipValue();
                        }
                    }
                    in.endObject();
                }
                default -> in.skipValue();
            }
        }
        in.endObject();
        return buy > 0 || sell > 0 ? new Bazaar(buy, sell, bought, sold) : null;
    }

    private static double readFirstOrder(JsonReader in) throws IOException {
        double price = 0;
        boolean first = true;
        in.beginArray();
        while (in.hasNext()) {
            if (!first) {
                in.skipValue();
                continue;
            }
            first = false;
            in.beginObject();
            while (in.hasNext()) {
                if (in.nextName().equals("pricePerUnit")) {
                    price = readNumber(in);
                } else {
                    in.skipValue();
                }
            }
            in.endObject();
        }
        in.endArray();
        return price;
    }

    private static void readBinInto(JsonReader in, String id, CompactBinMap.Builder builder) throws IOException {
        double price = 0;
        double average7d = 0;
        double average30d = 0;
        in.beginObject();
        while (in.hasNext()) {
            switch (in.nextName()) {
                case "price" -> price = readNumber(in);
                case "avg7d" -> average7d = readNumber(in);
                case "avg30d" -> average30d = readNumber(in);
                default -> in.skipValue();
            }
        }
        in.endObject();
        if (price > 0) {
            builder.put(id, price, average7d, average30d);
        }
    }

    /** 0 for null and anything else that is not a number. */
    static double readNumber(JsonReader in) throws IOException {
        if (in.peek() == JsonToken.NUMBER) {
            return in.nextDouble();
        }
        in.skipValue();
        return 0;
    }

    // ── Compact memory-saving maps ──────────────────────────────────────────────

    /**
     * Compact immutable {@link Map} for a single star's Bazaar costs, avoiding {@code HashMap.Node}
     * and boxed {@code Integer} retention (~60% smaller than {@code Map.copyOf} + boxed ints).
     */
    sealed interface StarCostMap extends Map<String, Integer>
            permits EmptyStarCost, SingleStarCost, MultiStarCost {

        /** Computes total Bazaar buy cost without entry/boxing allocations, or 0 if any product has no price. */
        double costIn(Map<String, Bazaar> bazaar);

        int entryCount();

        String productAt(int index);

        int amountAt(int index);
    }

    static final class EmptyStarCost extends AbstractMap<String, Integer> implements StarCostMap {
        static final EmptyStarCost INSTANCE = new EmptyStarCost();

        private EmptyStarCost() {}

        @Override
        public double costIn(Map<String, Bazaar> bazaar) {
            return 0;
        }

        @Override
        public int entryCount() {
            return 0;
        }

        @Override
        public String productAt(int index) {
            throw new IndexOutOfBoundsException(index);
        }

        @Override
        public int amountAt(int index) {
            throw new IndexOutOfBoundsException(index);
        }

        @Override
        public int size() {
            return 0;
        }

        @Override
        public Integer get(Object key) {
            return null;
        }

        @Override
        public Set<Entry<String, Integer>> entrySet() {
            return Set.of();
        }
    }

    static final class SingleStarCost extends AbstractMap<String, Integer> implements StarCostMap {
        private final String product;
        private final int amount;

        SingleStarCost(String product, int amount) {
            this.product = product;
            this.amount = amount;
        }

        @Override
        public double costIn(Map<String, Bazaar> bazaar) {
            Bazaar price = bazaar.get(product);
            return price == null || price.buy() <= 0 ? 0 : price.buy() * amount;
        }

        @Override
        public int entryCount() {
            return 1;
        }

        @Override
        public String productAt(int index) {
            if (index != 0) throw new IndexOutOfBoundsException(index);
            return product;
        }

        @Override
        public int amountAt(int index) {
            if (index != 0) throw new IndexOutOfBoundsException(index);
            return amount;
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public boolean containsKey(Object key) {
            return product.equals(key);
        }

        @Override
        public Integer get(Object key) {
            return product.equals(key) ? amount : null;
        }

        @Override
        public Set<Entry<String, Integer>> entrySet() {
            return Set.of(Map.entry(product, amount));
        }
    }

    static final class MultiStarCost extends AbstractMap<String, Integer> implements StarCostMap {
        private final String[] products;
        private final int[] amounts;

        MultiStarCost(String[] products, int[] amounts) {
            this.products = products;
            this.amounts = amounts;
        }

        @Override
        public double costIn(Map<String, Bazaar> bazaar) {
            double cost = 0;
            for (int i = 0; i < products.length; i++) {
                Bazaar price = bazaar.get(products[i]);
                if (price == null || price.buy() <= 0) {
                    return 0;
                }
                cost += price.buy() * amounts[i];
            }
            return cost;
        }

        @Override
        public int entryCount() {
            return products.length;
        }

        @Override
        public String productAt(int index) {
            return products[index];
        }

        @Override
        public int amountAt(int index) {
            return amounts[index];
        }

        @Override
        public int size() {
            return products.length;
        }

        @Override
        public boolean containsKey(Object key) {
            for (String p : products) {
                if (p.equals(key)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public Integer get(Object key) {
            for (int i = 0; i < products.length; i++) {
                if (products[i].equals(key)) {
                    return amounts[i];
                }
            }
            return null;
        }

        @Override
        public Set<Entry<String, Integer>> entrySet() {
            return new AbstractSet<>() {
                @Override
                public Iterator<Entry<String, Integer>> iterator() {
                    return new Iterator<>() {
                        private int idx;

                        @Override
                        public boolean hasNext() {
                            return idx < products.length;
                        }

                        @Override
                        public Entry<String, Integer> next() {
                            if (idx >= products.length) {
                                throw new NoSuchElementException();
                            }
                            int i = idx++;
                            return Map.entry(products[i], amounts[i]);
                        }
                    };
                }

                @Override
                public int size() {
                    return products.length;
                }
            };
        }
    }

    /**
     * Compact read-only {@link Map} storing thousands of BIN prices in flat primitive {@code double[]}
     * arrays instead of one {@link Bin} + {@code HashMap.Node} object per entry.
     */
    private static final class CompactBinMap extends AbstractMap<String, Bin> {
        private final Object2IntOpenHashMap<String> index;
        private final double[] prices;
        private final double[] avg7d;
        private final double[] avg30d;

        private CompactBinMap(Object2IntOpenHashMap<String> index, double[] prices, double[] avg7d, double[] avg30d) {
            this.index = index;
            this.prices = prices;
            this.avg7d = avg7d;
            this.avg30d = avg30d;
        }

        @Override
        public int size() {
            return index.size();
        }

        @Override
        public boolean isEmpty() {
            return index.isEmpty();
        }

        @Override
        public boolean containsKey(Object key) {
            return key instanceof String s && index.containsKey(s);
        }

        @Override
        public Bin get(Object key) {
            if (!(key instanceof String s)) {
                return null;
            }
            int i = index.getInt(s);
            return i < 0 ? null : new Bin(prices[i], avg7d[i], avg30d[i]);
        }

        @Override
        public Set<Entry<String, Bin>> entrySet() {
            return new AbstractSet<>() {
                @Override
                public Iterator<Entry<String, Bin>> iterator() {
                    var it = index.object2IntEntrySet().fastIterator();
                    return new Iterator<>() {
                        @Override
                        public boolean hasNext() {
                            return it.hasNext();
                        }

                        @Override
                        public Entry<String, Bin> next() {
                            var e = it.next();
                            int i = e.getIntValue();
                            return Map.entry(e.getKey(), new Bin(prices[i], avg7d[i], avg30d[i]));
                        }
                    };
                }

                @Override
                public int size() {
                    return index.size();
                }
            };
        }

        static final class Builder {
            private final Object2IntOpenHashMap<String> index;
            private double[] prices;
            private double[] avg7d;
            private double[] avg30d;
            private int size;

            Builder(int initialCapacity) {
                this.index = new Object2IntOpenHashMap<>(initialCapacity);
                this.index.defaultReturnValue(-1);
                this.prices = new double[initialCapacity];
                this.avg7d = new double[initialCapacity];
                this.avg30d = new double[initialCapacity];
            }

            void put(String id, double price, double a7, double a30) {
                int existing = index.putIfAbsent(id, size);
                if (existing >= 0) {
                    prices[existing] = price;
                    avg7d[existing] = a7;
                    avg30d[existing] = a30;
                    return;
                }
                if (size == prices.length) {
                    int nextCap = size + (size >> 1) + 16;
                    prices = Arrays.copyOf(prices, nextCap);
                    avg7d = Arrays.copyOf(avg7d, nextCap);
                    avg30d = Arrays.copyOf(avg30d, nextCap);
                }
                prices[size] = price;
                avg7d[size] = a7;
                avg30d[size] = a30;
                size++;
            }

            CompactBinMap build() {
                index.trim();
                return new CompactBinMap(
                        index,
                        size == prices.length ? prices : Arrays.copyOf(prices, size),
                        size == avg7d.length ? avg7d : Arrays.copyOf(avg7d, size),
                        size == avg30d.length ? avg30d : Arrays.copyOf(avg30d, size));
            }
        }
    }
}
