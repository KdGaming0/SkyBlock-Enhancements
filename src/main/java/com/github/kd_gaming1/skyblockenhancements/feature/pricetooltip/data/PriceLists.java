package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
            stars = stars == null ? List.of() : stars.stream().map(Map::copyOf).toList();
        }
    }

    /** Not a Bazaar product, so that whatever costs it has no price. */
    private static final String UNKNOWN_COST = "?";
    private static final String ATTRIBUTE_PREFIX = "ATTRIBUTE_SHARD_";

    @FunctionalInterface
    private interface ValueReader<T> {
        /** Null to leave the entry out. */
        T read(JsonReader in) throws IOException;
    }

    private PriceLists() {}

    static Map<String, Bazaar> readBazaar(Reader reader) throws IOException {
        return readMap(reader, "products", PriceLists::readBazaarProduct);
    }

    static Map<String, Bin> readBins(Reader reader) throws IOException {
        return readMap(reader, "products", PriceLists::readBin);
    }

    /** What George pays, by the names that pets have in the auction list. */
    static Map<String, Double> readGeorge(Reader reader) throws IOException {
        return readMap(reader, "prices", in -> {
            double price = readNumber(in);
            return price > 0 ? price : null;
        });
    }

    static Map<String, ItemInfo> readItems(Reader reader) throws IOException {
        return readArray(reader, "items", PriceLists::readItem);
    }

    /**
     * The Bazaar product of every shard, by the attribute in its item data and by its name in menus. These cannot be
     * confused, since attributes are in capital letters.
     */
    static Map<String, String> readShards(Reader reader) throws IOException {
        return readArray(reader, "attributes", PriceLists::readShard);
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

    private static void readItem(JsonReader in, Map<String, ItemInfo> items) throws IOException {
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
                case "upgrade_costs" -> stars = readStars(in);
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

    private static List<Map<String, Integer>> readStars(JsonReader in) throws IOException {
        List<Map<String, Integer>> stars = new ArrayList<>();
        in.beginArray();
        while (in.hasNext()) {
            Map<String, Integer> costs = new HashMap<>();
            in.beginArray();
            while (in.hasNext()) {
                readCost(in, costs);
            }
            in.endArray();
            stars.add(costs);
        }
        in.endArray();
        return stars;
    }

    private static void readCost(JsonReader in, Map<String, Integer> costs) throws IOException {
        String product = UNKNOWN_COST;
        int amount = 0;
        in.beginObject();
        while (in.hasNext()) {
            switch (in.nextName()) {
                case "essence_type" -> product = "ESSENCE_" + in.nextString();
                case "item_id" -> product = in.nextString();
                case "amount" -> amount = (int) readNumber(in);
                default -> in.skipValue();
            }
        }
        in.endObject();
        costs.merge(product, amount, Integer::sum);
    }

    @FunctionalInterface
    private interface EntryReader<T> {
        /** Adds nothing to leave it out. */
        void read(JsonReader in, Map<String, T> entries) throws IOException;
    }

    /** Reads the array with this name, and skips everything else. */
    private static <T> Map<String, T> readArray(Reader reader, String name, EntryReader<T> entryReader)
            throws IOException {
        return readSection(reader, name, (in, entries) -> {
            in.beginArray();
            while (in.hasNext()) {
                entryReader.read(in, entries);
            }
            in.endArray();
        });
    }

    /** Reads the object with this name, and skips everything else. */
    private static <T> Map<String, T> readMap(Reader reader, String name, ValueReader<T> values) throws IOException {
        return readSection(reader, name, (in, entries) -> {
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

    private static <T> Map<String, T> readSection(Reader reader, String name, EntryReader<T> section)
            throws IOException {
        Map<String, T> entries = new HashMap<>();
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
        return notEmpty(entries);
    }

    /** An empty list is an error message or a changed format, and must not replace the prices from before. */
    private static <T> Map<String, T> notEmpty(Map<String, T> prices) throws IOException {
        if (prices.isEmpty()) {
            throw new IOException("There are no prices in the list");
        }
        return prices;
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

    private static Bin readBin(JsonReader in) throws IOException {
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
        return price > 0 ? new Bin(price, average7d, average30d) : null;
    }

    /** 0 for null and anything else that is not a number. */
    private static double readNumber(JsonReader in) throws IOException {
        if (in.peek() == JsonToken.NUMBER) {
            return in.nextDouble();
        }
        in.skipValue();
        return 0;
    }
}
