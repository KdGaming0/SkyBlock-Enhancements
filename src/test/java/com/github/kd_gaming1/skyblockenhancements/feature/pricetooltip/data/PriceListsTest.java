package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bazaar;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bin;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.ItemInfo;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Version;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PriceListsTest {

    @Test
    void bazaarUsesTheFirstOrders() throws IOException {
        Map<String, Bazaar> prices = PriceLists.readBazaar(new StringReader("""
                {"success":true,"lastUpdated":1,"products":{
                 "A":{"product_id":"A",
                  "sell_summary":[{"amount":1,"pricePerUnit":1276.0,"orders":1},{"pricePerUnit":3}],
                  "buy_summary":[{"amount":1,"pricePerUnit":1358.3,"orders":1},{"pricePerUnit":9999}],
                  "quick_status":{"productId":"A","buyPrice":5,"buyMovingWeek":10,"sellMovingWeek":20}},
                 "ONLY_BUY":{"buy_summary":[{"pricePerUnit":2}],"sell_summary":[]},
                 "NO_ORDERS":{"buy_summary":[],"sell_summary":[],"quick_status":{"buyMovingWeek":0}}}}
                """));

        assertEquals(
                Map.of("A", new Bazaar(1358.3, 1276, 10, 20), "ONLY_BUY", new Bazaar(2, 0, 0, 0)), prices);
    }

    @Test
    void binsMayHaveNoAverage() throws IOException {
        Map<String, Bin> prices = PriceLists.readBins(new StringReader("""
                {"status":"ok","products":{
                 "HYPERION":{"price":501000000.0,"item_name":"Hyperion","count":1,"avg7d":499020279,"avg30d":514834020},
                 "NEW":{"price":5,"avg7d":null},
                 "FREE":{"price":0}}}
                """));

        assertEquals(
                Map.of("HYPERION", new Bin(501_000_000, 499_020_279, 514_834_020), "NEW", new Bin(5, 0, 0)),
                prices);
    }

    @Test
    void itemsWithoutAnythingToShowAreLeftOut() throws IOException {
        Map<String, ItemInfo> items = PriceLists.readItems(new StringReader("""
                {"success":true,"items":[
                 {"material":"PAPER","npc_sell_price":0.5,"id":"A","stats":{"x":[1]}},
                 {"id":"B"},
                 {"id":"C","npc_sell_price":0},
                 {"motes_sell_price":15,"npc_sell_price":0.25,"id":"STICK"},
                 {"id":"SWORD","dungeon_item_conversion_cost":{"essence_type":"DRAGON","amount":10},"upgrade_costs":[
                  [{"type":"ESSENCE","essence_type":"DRAGON","amount":10}],
                  [{"type":"ESSENCE","essence_type":"DRAGON","amount":20},{"type":"ITEM","item_id":"GEM","amount":2},
                   {"type":"COINS","coins":5}]]}]}
                """));

        assertEquals(
                Map.of(
                        "A", new ItemInfo(0.5, 0, List.of(), false),
                        "STICK", new ItemInfo(0.25, 15, List.of(), false),
                        "SWORD", new ItemInfo(
                                0, 0,
                                List.of(Map.of("ESSENCE_DRAGON", 10), Map.of("ESSENCE_DRAGON", 20, "GEM", 2, "?", 0)),
                                true)),
                items);
    }

    @Test
    void itemsWithTheSameStarCostsShareThem(@TempDir Path folder) throws IOException {
        Map<String, ItemInfo> items = PriceLists.readItems(new StringReader("""
                {"items":[
                 {"id":"HELMET","upgrade_costs":[[{"essence_type":"WITHER","amount":10}],[{"item_id":"GEM","amount":2}]]},
                 {"id":"BOOTS","upgrade_costs":[[{"essence_type":"WITHER","amount":10}],[{"item_id":"GEM","amount":2}]]},
                 {"id":"SWORD","upgrade_costs":[[{"essence_type":"WITHER","amount":11}],[{"item_id":"GEM","amount":2}]]}]}
                """));
        assertSharedStars(items);

        PriceFile<ItemInfo> file = new PriceFile<>(folder.resolve("items.json"), ItemInfo.class);
        file.write(new PriceSource.Snapshot<>(items, Version.NONE, 1));
        Map<String, ItemInfo> saved = file.read().value();
        assertEquals(items, saved);
        assertSharedStars(saved);
    }

    private static void assertSharedStars(Map<String, ItemInfo> items) {
        assertSame(items.get("HELMET").stars(), items.get("BOOTS").stars());
        assertEquals(Map.of("ESSENCE_WITHER", 11), items.get("SWORD").stars().getFirst());
    }

    @Test
    void shardsHaveTwoNames() throws IOException {
        Map<String, String> products = PriceLists.readShards(new StringReader("""
                {"attribute_levelling":{"COMMON":[1,3]},"attributes":[
                 {"bazaarName":"SHARD_SEA_ARCHER","displayName":"Bogged","internalName":"ATTRIBUTE_SHARD_HUNTER;1",
                  "family":["Undead"]},
                 {"bazaarName":"","displayName":"Rainbug","internalName":"ATTRIBUTE_SHARD_MIRACLE_CHANCE;1"}]}
                """));

        assertEquals(Map.of("HUNTER", "SHARD_SEA_ARCHER", "Bogged", "SHARD_SEA_ARCHER"), products);
    }

    @Test
    void georgeDoesNotBuyEverything() throws IOException {
        Map<String, Double> prices = PriceLists.readGeorge(new StringReader("""
                {"license1":"Wiki","notice":"","prices":{"AMMONITE;4":5000,"BINGO;0":0,"EERIE;2":null}}
                """));

        assertEquals(Map.of("AMMONITE;4", 5000.0), prices);
    }

    @Test
    void errorsAreNotEmptyLists() {
        String error = "{\"success\":false,\"cause\":\"Down\"}";
        assertThrows(IOException.class, () -> PriceLists.readBazaar(new StringReader(error)));
        assertThrows(IOException.class, () -> PriceLists.readBins(new StringReader("{\"products\":{}}")));
        assertThrows(IOException.class, () -> PriceLists.readItems(new StringReader(error)));
    }
}
