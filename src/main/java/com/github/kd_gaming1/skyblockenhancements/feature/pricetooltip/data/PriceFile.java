package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.EmptyStarCost;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.ItemInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.MultiStarCost;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.SingleStarCost;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.StarCostMap;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.StarLists;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceSource.Snapshot;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Version;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A list on disk, for the ones that rarely change. {@code T} is what it has for each name.
 *
 * <p>Uses streaming {@link JsonReader}/{@link JsonWriter} directly to avoid reflective {@code Gson}
 * initialization, {@code LinkedTreeMap} node overhead, and duplicate star-cost map copies.
 */
final class PriceFile<T> implements PriceSource.Store<Map<String, T>> {

    private final Path file;
    private final Class<T> valueType;

    PriceFile(Path file, Class<T> valueType) {
        this.file = file;
        this.valueType = valueType;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Snapshot<Map<String, T>> read() {
        if (!Files.exists(file)) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8);
                JsonReader in = new JsonReader(reader)) {
            String etag = null;
            String lastModified = null;
            long checkedAt = 0;
            Map<String, ?> values = null;
            in.beginObject();
            while (in.hasNext()) {
                switch (in.nextName()) {
                    case "etag" -> etag = nextNullableString(in);
                    case "lastModified" -> lastModified = nextNullableString(in);
                    case "checkedAt" -> checkedAt = in.nextLong();
                    case "values" -> values = readValues(in);
                    default -> in.skipValue();
                }
            }
            in.endObject();
            if (values == null || values.isEmpty()) {
                return null;
            }
            return new Snapshot<>((Map<String, T>) values, new Version(etag, lastModified), checkedAt);
        } catch (IOException | RuntimeException e) {
            SkyblockEnhancements.LOGGER.warn("Could not read {}", file.getFileName(), e);
            return null;
        }
    }

    @Override
    public void write(Snapshot<Map<String, T>> snapshot) {
        Version version = snapshot.version();
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path tmp = Files.createTempFile(parent != null ? parent : Path.of("."), file.getFileName() + ".", ".tmp");
            try {
                try (BufferedWriter bw = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8);
                        JsonWriter out = new JsonWriter(bw)) {
                    out.beginObject();
                    if (version.etag() != null) {
                        out.name("etag").value(version.etag());
                    }
                    if (version.lastModified() != null) {
                        out.name("lastModified").value(version.lastModified());
                    }
                    out.name("checkedAt").value(snapshot.checkedAt());
                    out.name("values");
                    writeValues(out, snapshot.value());
                    out.endObject();
                }
                AtomicFiles.moveIntoPlace(tmp, file);
            } finally {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException e) {
                    SkyblockEnhancements.LOGGER.debug("Could not delete temp file {}", tmp, e);
                }
            }
        } catch (IOException | RuntimeException e) {
            SkyblockEnhancements.LOGGER.warn("Could not save {}", file.getFileName(), e);
        }
    }

    private Map<String, ?> readValues(JsonReader in) throws IOException {
        if (in.peek() == JsonToken.NULL) {
            in.nextNull();
            return null;
        }
        if (valueType == ItemInfo.class) {
            return readItemMap(in);
        }
        if (valueType == Double.class) {
            return readDoubleMap(in);
        }
        if (valueType == String.class) {
            return readStringMap(in);
        }
        throw new IllegalStateException("Unsupported PriceFile value type: " + valueType.getName());
    }

    private void writeValues(JsonWriter out, Map<String, T> values) throws IOException {
        out.beginObject();
        if (valueType == ItemInfo.class) {
            for (Map.Entry<String, T> entry : values.entrySet()) {
                out.name(entry.getKey());
                writeItemInfo(out, (ItemInfo) entry.getValue());
            }
        } else if (valueType == Double.class) {
            if (values instanceof Object2DoubleMap<?> fast) {
                for (Object2DoubleMap.Entry<?> entry : fast.object2DoubleEntrySet()) {
                    out.name((String) entry.getKey()).value(entry.getDoubleValue());
                }
            } else {
                for (Map.Entry<String, T> entry : values.entrySet()) {
                    out.name(entry.getKey()).value((Double) entry.getValue());
                }
            }
        } else if (valueType == String.class) {
            for (Map.Entry<String, T> entry : values.entrySet()) {
                out.name(entry.getKey()).value((String) entry.getValue());
            }
        } else {
            throw new IllegalStateException("Unsupported PriceFile value type: " + valueType.getName());
        }
        out.endObject();
    }

    private static Map<String, ItemInfo> readItemMap(JsonReader in) throws IOException {
        Object2ObjectOpenHashMap<String, ItemInfo> map = new Object2ObjectOpenHashMap<>(4_500);
        HashMap<String, String> pool = new HashMap<>(256);
        StarLists starLists = new StarLists();
        in.beginObject();
        while (in.hasNext()) {
            String key = in.nextName();
            if (in.peek() == JsonToken.NULL) {
                return null;
            }
            ItemInfo info = readItemInfo(in, pool, starLists);
            if (info == null) {
                return null;
            }
            map.put(key, info);
        }
        in.endObject();
        map.trim();
        return map;
    }

    private static ItemInfo readItemInfo(JsonReader in, HashMap<String, String> pool, StarLists starLists)
            throws IOException {
        double npc = 0;
        double motes = 0;
        List<Map<String, Integer>> stars = List.of();
        boolean needsConversion = false;
        in.beginObject();
        while (in.hasNext()) {
            switch (in.nextName()) {
                case "npc" -> npc = in.nextDouble();
                case "motes" -> motes = in.nextDouble();
                case "needsConversion" -> needsConversion = in.nextBoolean();
                case "stars" -> {
                    if (in.peek() == JsonToken.NULL) {
                        in.nextNull();
                        stars = List.of();
                    } else {
                        stars = readStarList(in, pool);
                        if (stars == null) {
                            return null;
                        }
                        stars = starLists.share(stars);
                    }
                }
                default -> in.skipValue();
            }
        }
        in.endObject();
        return new ItemInfo(npc, motes, stars, needsConversion);
    }

    private static List<Map<String, Integer>> readStarList(JsonReader in, HashMap<String, String> pool)
            throws IOException {
        List<Map<String, Integer>> stars = null;
        in.beginArray();
        while (in.hasNext()) {
            if (in.peek() == JsonToken.NULL) {
                return null;
            }
            StarCostMap cost = readStarCost(in, pool);
            if (cost == null) {
                return null;
            }
            if (stars == null) {
                stars = new ArrayList<>(5);
            }
            stars.add(cost);
        }
        in.endArray();
        return stars == null ? List.of() : List.copyOf(stars);
    }

    private static StarCostMap readStarCost(JsonReader in, HashMap<String, String> pool) throws IOException {
        String firstProduct = null;
        int firstAmount = 0;
        String[] products = null;
        int[] amounts = null;
        int size = 0;
        in.beginObject();
        while (in.hasNext()) {
            String product = PriceLists.internProduct(in.nextName(), pool);
            if (in.peek() == JsonToken.NULL) {
                return null;
            }
            int amount = in.nextInt();
            if (size == 0) {
                firstProduct = product;
                firstAmount = amount;
                size = 1;
            } else {
                if (products == null) {
                    products = new String[4];
                    amounts = new int[4];
                    products[0] = firstProduct;
                    amounts[0] = firstAmount;
                }
                if (size == products.length) {
                    products = Arrays.copyOf(products, size * 2);
                    amounts = Arrays.copyOf(amounts, size * 2);
                }
                products[size] = product;
                amounts[size] = amount;
                size++;
            }
        }
        in.endObject();
        if (size == 0) {
            return EmptyStarCost.INSTANCE;
        }
        if (size == 1) {
            return new SingleStarCost(firstProduct, firstAmount);
        }
        return new MultiStarCost(
                size == products.length ? products : Arrays.copyOf(products, size),
                size == amounts.length ? amounts : Arrays.copyOf(amounts, size));
    }

    private static void writeItemInfo(JsonWriter out, ItemInfo info) throws IOException {
        out.beginObject();
        if (info.npc() != 0) {
            out.name("npc").value(info.npc());
        }
        if (info.motes() != 0) {
            out.name("motes").value(info.motes());
        }
        if (info.needsConversion()) {
            out.name("needsConversion").value(true);
        }
        List<Map<String, Integer>> stars = info.stars();
        if (!stars.isEmpty()) {
            out.name("stars");
            out.beginArray();
            for (int i = 0, len = stars.size(); i < len; i++) {
                Map<String, Integer> star = stars.get(i);
                out.beginObject();
                if (star instanceof StarCostMap compact) {
                    for (int j = 0, n = compact.entryCount(); j < n; j++) {
                        out.name(compact.productAt(j)).value(compact.amountAt(j));
                    }
                } else {
                    for (Map.Entry<String, Integer> e : star.entrySet()) {
                        out.name(e.getKey()).value(e.getValue());
                    }
                }
                out.endObject();
            }
            out.endArray();
        }
        out.endObject();
    }

    private static Map<String, Double> readDoubleMap(JsonReader in) throws IOException {
        Object2DoubleOpenHashMap<String> map = new Object2DoubleOpenHashMap<>(400);
        map.defaultReturnValue(0.0);
        in.beginObject();
        while (in.hasNext()) {
            String key = in.nextName();
            if (in.peek() == JsonToken.NULL) {
                return null;
            }
            map.put(key, in.nextDouble());
        }
        in.endObject();
        map.trim();
        return map;
    }

    private static Map<String, String> readStringMap(JsonReader in) throws IOException {
        Object2ObjectOpenHashMap<String, String> map = new Object2ObjectOpenHashMap<>(400);
        HashMap<String, String> pool = new HashMap<>(256);
        in.beginObject();
        while (in.hasNext()) {
            String key = in.nextName();
            if (in.peek() == JsonToken.NULL) {
                return null;
            }
            String val = in.nextString();
            String shared = pool.putIfAbsent(val, val);
            map.put(key, shared != null ? shared : val);
        }
        in.endObject();
        map.trim();
        return map;
    }

    private static String nextNullableString(JsonReader in) throws IOException {
        if (in.peek() == JsonToken.NULL) {
            in.nextNull();
            return null;
        }
        return in.nextString();
    }
}
