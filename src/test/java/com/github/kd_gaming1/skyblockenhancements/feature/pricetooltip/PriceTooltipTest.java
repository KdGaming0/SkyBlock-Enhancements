package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceTooltip.Place;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceData;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo.Age;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceKey;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bazaar;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bin;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.ItemInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceSource;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.Amounts;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.HeldKeys;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.KeyAmounts.Key;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.KeyAmounts;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.NumberLook;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLookPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Look;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.TextLook;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.StreamResult;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Version;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PriceTooltipTest {

    private static final PriceStyle DEFAULTS = PriceStyle.DEFAULT.withKeyHint(false);
    private static final Amounts ONE = amounts(true, false, false);
    private static final PriceStyle WITH_AGE =
            DEFAULTS.withLine(PriceLine.AGE, line -> line.withShow(Show.ON_SHIFT));
    private static final Place HUB = new Place(false, false);
    private static final List<Map<String, Integer>> STARS =
            List.of(Map.of("ESSENCE_WITHER", 100), Map.of("ESSENCE_WITHER", 200, "GEM", 50), Map.of("ESSENCE_WITHER", 500));

    private long now = 1_000_000;
    private boolean offline;
    /** The names of the lists that cannot be downloaded. */
    private final Set<String> missing = new HashSet<>();
    private Place place = HUB;
    /** Runs the downloads, right away unless a test holds them back. */
    private Executor downloads = Runnable::run;
    private final List<Runnable> waiting = new ArrayList<>();

    private final PriceTooltip feature = new PriceTooltip(new PriceData(
            source("Bazaar", Map.of(
                    "ENCHANTED_DIAMOND", new Bazaar(1358.3, 1276, 5_371_369, 17_510_708),
                    "ENCHANTED_HONEYCOMB", new Bazaar(16_067.9, 16_100, 1, 1),
                    "GEM", new Bazaar(20, 10, 1, 1),
                    "ESSENCE_WITHER", new Bazaar(2_000, 1_900, 1, 1),
                    "SHARD_GROVE", new Bazaar(300, 200, 1, 1),
                    "ENCHANTMENT_SHARPNESS_7", new Bazaar(50, 40, 1, 1))),
            source("BIN", Map.of(
                    "HYPERION", new Bin(501_000_000, 499_020_279, 514_834_020),
                    "OVERPRICED", new Bin(151, 100, 0),
                    "SOLD_TO_NPCS", new Bin(900, 800, 0),
                    "ELEPHANT;4", new Bin(17_000_000, 15_967_880, 16_342_958),
                    "ELEPHANT;4+100", new Bin(18_000_000, 0, 0),
                    "BAL;4+100", new Bin(20_000_000, 0, 0),
                    "BLOOD_2_RUNE;3", new Bin(5, 0, 0),
                    "RED_ROSE-4", new Bin(7, 0, 0))),
            source("NPC", Map.of(
                    "ENCHANTED_DIAMOND", new ItemInfo(1280, 0, null, false),
                    "ENCHANTED_HONEYCOMB", new ItemInfo(16_000, 0, null, false),
                    "GEM", new ItemInfo(9, 0, null, false),
                    "SOLD_TO_NPCS", new ItemInfo(3, 0, null, false),
                    "STICK", new ItemInfo(0.25, 15, null, false),
                    "SCYLLA", new ItemInfo(0, 0, STARS, false),
                    "DRAGON_SWORD", new ItemInfo(0, 0, STARS, true),
                    "ODD_SWORD", new ItemInfo(
                            0, 0, List.of(Map.of("ESSENCE_WITHER", 1), Map.of("NOT_SOLD", 1)), false))),
            source("George", Map.of("ELEPHANT;4", 15_000_000.0)),
            source("shard", Map.of("GROVE_ELEMENTAL", "SHARD_GROVE", "Grove", "SHARD_GROVE"))), PriceTooltipTest::textWidth);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Items.STONE.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
    }

    @Test
    void compactShowsOnlyTheMainPrices() {
        assertLines(item("ENCHANTED_DIAMOND", 64), DEFAULTS, false,
                "",
                "◆ Bazaar Buy: 1,358 (x64: 86.9k)",
                "◆ Bazaar Sell: 1,276 (x64: 81.7k)",
                "◆ NPC Sell: 1,280 (x64: 81.9k) ← best");
        assertLines(item("HYPERION", 1), DEFAULTS, false, "", "◆ Lowest BIN: 501M", "◆ 7-Day Average: 499M");
    }

    @Test
    void shiftAddsDetails() {
        assertLines(item("ENCHANTED_DIAMOND", 1), WITH_AGE, true,
                "",
                "◆ Bazaar Buy: 86.9k (x64)",
                "◆ Bazaar Sell: 81.7k (x64)",
                "◆ NPC Sell: 81.9k (x64) ← best",
                "◆ Bazaar Spread: 82.3 (6.4%)",
                "◆ Weekly Volume: 5.37M bought, 17.5M sold",
                "◆ Prices Last Updated: just now");
        now += Duration.ofMinutes(3).toMillis();
        assertLines(item("HYPERION", 1), WITH_AGE, true,
                "", "◆ Lowest BIN: 501M", "◆ 7-Day Average: 499M", "◆ 30-Day Average: 515M", "◆ Price Trend: ▼ 3%",
                "◆ Prices Last Updated: 3 min ago");
    }

    @Test
    void auctionPricesAreAboveWhatNpcsPay() {
        assertLines(item("SOLD_TO_NPCS", 1), DEFAULTS, false,
                "", "◆ Lowest BIN: 900", "◆ 7-Day Average: 800", "◆ NPC Sell: 3");
    }

    @Test
    void theBestSaleIsAfterTax() {
        // 16,100 is more than the NPC pays, but not after the tax.
        assertEquals("◆ NPC Sell: 16k ← best", hover(item("ENCHANTED_HONEYCOMB", 1), DEFAULTS, false).getLast());
        assertLines(item("GEM", 1), DEFAULTS, false,
                "", "◆ Bazaar Buy: 20", "◆ Bazaar Sell: 10 ← best", "◆ NPC Sell: 9");
    }

    @Test
    void warnsAboutHighBins() {
        assertLines(item("OVERPRICED", 1), DEFAULTS, false,
                "", "◆ Lowest BIN: 151 ⚠ above usual", "◆ 7-Day Average: 100");
    }

    @Test
    void switchedOffPartsAreLeftOut() {
        PriceStyle style = DEFAULTS
                .withWarning(DEFAULTS.warning().withOn(false))
                .withBest(DEFAULTS.best().withOn(false))
                .withAmounts(new KeyAmounts(ONE, ONE, ONE))
                .withLine(PriceLine.AVERAGE_7D, line -> line.withShow(Show.NEVER))
                .withLine(PriceLine.BAZAAR_BUY, line -> line.withShow(Show.WITHOUT_SHIFT))
                .withLine(PriceLine.SPREAD, line -> line.withShow(Show.NEVER))
                .withLine(PriceLine.VOLUME, line -> line.withShow(Show.NEVER));
        assertLines(item("OVERPRICED", 5), style, false, "", "◆ Lowest BIN: 151");
        assertLines(item("GEM", 1), style, false, "", "◆ Bazaar Buy: 20", "◆ Bazaar Sell: 10", "◆ NPC Sell: 9");
        assertLines(item("GEM", 1), style, true, "", "◆ Bazaar Sell: 10", "◆ NPC Sell: 9");

        // The age of prices that are not shown says nothing.
        PriceStyle onlyAge = style.withLine(PriceLine.LOWEST_BIN, line -> line.withShow(Show.NEVER));
        assertLines(item("HYPERION", 1), onlyAge.withLine(
                PriceLine.AVERAGE_30D, line -> line.withShow(Show.NEVER))
                .withLine(PriceLine.TREND, line -> line.withShow(Show.NEVER)), true);
    }

    @Test
    void examplesAreWrittenLikeTheTooltip() {
        NumberLook numbers = NumberLook.DEFAULT;
        assertEquals("1,250", PriceLines.example(numbers, ONE, 1_250, 16));
        assertEquals("20k (x16)", PriceLines.example(numbers, amounts(false, true, false), 1_250, 16));
        Amounts all = amounts(true, true, true);
        assertEquals("1,250 (x16: 20k, x64: 80k)", PriceLines.example(numbers, all, 1_250, 16));
        Amounts exact = new Amounts(false, false, true, true);
        assertEquals("80,000 (x64)", PriceLines.example(numbers, exact, 1_250, 16));
        assertEquals("1,250 (x16: 20,000, x64: 80,000)",
                PriceLines.example(numbers, exact.withCountsOf(all), 1_250, 16));
        assertTrue(exact.withCountsOf(all).hasCountsOf(all));
    }

    @Test
    void keysCanChangeTheAmounts() {
        ItemStack stack = item("GEM", 5);
        PriceStyle style = DEFAULTS.withBest(DEFAULTS.best().withOn(false));
        assertEquals("◆ Bazaar Buy: 20 (x5: 100)", hover(stack, style, HeldKeys.NONE).get(1));
        assertEquals("◆ Bazaar Buy: 1,280 (x64)", hover(stack, style, HeldKeys.SHIFT).get(1));
        assertEquals("◆ Bazaar Buy: 20 (x5: 100, x64: 1,280)", hover(stack, style, HeldKeys.CTRL).get(1));
        List<String> both = hover(stack, style, new HeldKeys(true, true));
        assertEquals("◆ Bazaar Buy: 20 (x5: 100, x64: 1,280)", both.get(1));
        assertEquals("◆ Bazaar Spread: 10 (100%)", both.get(4)); // The lines of Shift are still there.

        PriceStyle custom = style
                .withAmounts(new KeyAmounts(ONE, amounts(true, true, true), amounts(false, true, true)))
                .withLine(PriceLine.NPC_SELL, line -> line.withAmounts(
                        new KeyAmounts(ONE, amounts(false, true, false), amounts(false, false, true))));
        assertEquals("◆ Bazaar Buy: 20", hover(stack, custom, HeldKeys.NONE).get(1));
        assertEquals("◆ Bazaar Buy: 20 (x5: 100, x64: 1,280)", hover(stack, custom, HeldKeys.SHIFT).get(1));
        assertEquals("◆ NPC Sell: 45 (x5)", hover(stack, custom, HeldKeys.SHIFT).get(3));
        assertEquals("◆ Bazaar Buy: 100 (x5, x64: 1,280)", hover(stack, custom, HeldKeys.CTRL).get(1));
        assertEquals("◆ NPC Sell: 576 (x64)", hover(stack, custom, HeldKeys.CTRL).get(3));
    }

    @Test
    void amountsThatMakeNoSenseAreLeftOut() {
        assertEquals("◆ Bazaar Buy: 20", hover(item("GEM", 1), DEFAULTS, HeldKeys.NONE).get(1));
        assertEquals("◆ Bazaar Buy: 20 (x64: 1,280)", hover(item("GEM", 64), DEFAULTS, HeldKeys.CTRL).get(1));
        PriceStyle onlyStacks = DEFAULTS.withAmounts(
                new KeyAmounts(ONE, amounts(true, true, true), amounts(false, false, true)));
        assertEquals("◆ Bazaar Buy: 20 (x64: 1,280)", hover(item("GEM", 64), onlyStacks, HeldKeys.SHIFT).get(1));
        // Nobody has 64 of these in one slot.
        assertEquals("◆ Lowest BIN: 501M", hover(item("HYPERION", 1), onlyStacks, HeldKeys.CTRL).get(1));
        assertEquals(ONE, amounts(false, false, false));
    }

    @Test
    void aFullStackIsAsBigAsTheItemAllows() {
        ItemStack pearls = withMaxStack(item("GEM", 3), 16);
        assertEquals("◆ Bazaar Buy: 320 (x16)", hover(pearls, DEFAULTS, HeldKeys.SHIFT).get(1));
        assertEquals("◆ Bazaar Buy: 20 (x3: 60, x16: 320)", hover(pearls, DEFAULTS, HeldKeys.CTRL).get(1));
        assertEquals(
                "Hold Shift for more, Ctrl for x16", hover(pearls, PriceStyle.DEFAULT, HeldKeys.NONE).getLast());
    }

    @Test
    void itemsThatDoNotStackKeepThePriceOfOne() {
        for (HeldKeys keys : List.of(HeldKeys.NONE, HeldKeys.SHIFT, HeldKeys.CTRL)) {
            List<String> prices = hover(book(7), DEFAULTS, keys);
            assertEquals(List.of("◆ Bazaar Buy: 50", "◆ Bazaar Sell: 40"), prices.subList(1, 3));
        }
        assertEquals("Hold Shift for more", hover(book(7), PriceStyle.DEFAULT, HeldKeys.NONE).getLast());

        // Like armor that an NPC buys, but that nobody sells in an auction.
        ItemStack armor = withMaxStack(item("STICK", 1), 1);
        assertLines(armor, PriceStyle.DEFAULT, false, "", "◆ NPC Sell: 0.25");
        assertLines(armor, PriceStyle.DEFAULT, true, "", "◆ NPC Sell: 0.25");
    }

    @Test
    void numbersCanBeWrittenOutWithAKey() {
        PriceStyle full = DEFAULTS.withAmounts(
                KeyAmounts.DEFAULT.with(Key.SHIFT, ONE.withFullNumbers(true)));
        assertEquals("◆ Lowest BIN: 501,000,000", hover(item("HYPERION", 1), full, HeldKeys.SHIFT).get(1));
        assertEquals("◆ Lowest BIN: 501M", hover(item("HYPERION", 1), full, HeldKeys.NONE).get(1));
        assertEquals("◆ Lowest BIN: 501M", hover(item("HYPERION", 1), full, HeldKeys.CTRL).get(1));
    }

    @Test
    void theHintOnlyNamesKeysThatDoSomething() {
        PriceStyle style = PriceStyle.DEFAULT;
        assertEquals("Hold Shift for more, Ctrl for x64", hover(item("GEM", 5), style, HeldKeys.NONE).getLast());
        assertEquals("Hold Shift for more", hover(item("GEM", 64), style, HeldKeys.NONE).getLast());
        assertEquals("Hold Shift for more", hover(item("HYPERION", 1), style, HeldKeys.NONE).getLast());
        assertEquals("Hold Shift for x64", hover(item("STICK", 1), style, HeldKeys.NONE).getLast());
        assertEquals("◆ NPC Sell: 0.25 (x64: 16)", hover(item("STICK", 1), style, HeldKeys.CTRL).getLast());
        // Shift only leaves out the price of one, and the total is already there.
        assertEquals("◆ NPC Sell: 0.25 (x64: 16)", hover(item("STICK", 64), style, HeldKeys.NONE).getLast());
        assertEquals("◆ NPC Sell: 16 (x64)", hover(item("STICK", 64), style, HeldKeys.SHIFT).getLast());

        PriceStyle likeBefore = style.withAmounts(
                new KeyAmounts(ONE, amounts(false, true, false), ONE.withFullNumbers(true)));
        assertEquals("Hold Shift for x5", hover(item("STICK", 5), likeBefore, HeldKeys.NONE).getLast());
        assertEquals(
                "Hold Shift for more, Ctrl for full numbers",
                hover(item("HYPERION", 1), likeBefore, HeldKeys.NONE).getLast());
    }

    @Test
    void theLookIsUsed() {
        Look look = DEFAULTS.look().withSymbol("•").withAfterLabel(" =").withUnit(" coins").withSpaceAbove(false)
                .withHeading(DEFAULTS.look().heading().withOn(true).withText("Worth"));
        PriceStyle style = DEFAULTS.withLook(look)
                .withLineAt(PriceLine.AVERAGE_7D, 0)
                .withLine(PriceLine.LOWEST_BIN, line -> line.withName("BIN").withLabel(TextLook.of(0x123456).withStrikethrough(true)));
        List<Component> lines = hoverLines(item("HYPERION", 1), style, false);
        assertEquals(
                List.of("Worth", "• 7-Day Average = 499M coins", "• BIN = 501M coins"),
                lines.stream().map(Component::getString).toList());

        List<Style> styles = new ArrayList<>();
        lines.getLast().getVisualOrderText().accept((_, letterStyle, letter) -> {
            if (letter == 'B') {
                styles.add(letterStyle);
            }
            return true;
        });
        assertEquals(1, styles.size());
        assertEquals(0x123456, styles.getFirst().getColor().getValue());
        assertTrue(styles.getFirst().isStrikethrough());
    }

    @Test
    void columnsEndAtTheSamePlace() {
        PriceStyle style = PriceLookPreset.TABLE.applyTo(DEFAULTS);
        for (ItemStack stack : List.of(item("ENCHANTED_DIAMOND", 64), item("ENCHANTED_HONEYCOMB", 7), item("HYPERION", 1))) {
            List<Component> lines = hoverLines(stack, style, true);
            assertEquals("Prices", lines.get(1).getString());
            int width = textWidth(lines.get(2));
            for (Component line : lines.subList(2, lines.size())) {
                assertEquals(width, textWidth(line), line.getString());
            }
        }
    }

    @Test
    void petsRunesAndBooksHaveTheirOwnNames() {
        CompoundTag pet = data("PET");
        pet.putString("petInfo", "{\"type\":\"ELEPHANT\",\"tier\":\"LEGENDARY\",\"exp\":1.5E7}");
        assertLines(item(pet, 1), DEFAULTS, false,
                "", "◆ Lowest BIN (any level): 17M", "◆ 7-Day Average: 16M", "◆ Lowest BIN (Lvl 100): 18M");
        assertLines(item(pet, 1), DEFAULTS, true,
                "", "◆ Lowest BIN (any level): 17M", "◆ 7-Day Average: 16M", "◆ Lowest BIN (Lvl 100): 18M",
                "◆ 30-Day Average: 16.3M", "◆ Price Trend: ▼ 2%", "◆ George: 15M");

        CompoundTag onlyLevel100 = data("PET");
        onlyLevel100.putString("petInfo", "{\"type\":\"BAL\",\"tier\":\"LEGENDARY\"}");
        assertLines(item(onlyLevel100, 1), DEFAULTS, true, "", "◆ Lowest BIN (Lvl 100): 20M");

        CompoundTag rune = data("RUNE");
        rune.put("runes", levels("BLOOD_2", 3));
        assertLines(item(rune, 1), DEFAULTS, false, "", "◆ Lowest BIN: 5");

        assertLines(book(7), DEFAULTS, false, "", "◆ Bazaar Buy: 50", "◆ Bazaar Sell: 40");

        assertLines(item("RED_ROSE:4", 1), DEFAULTS, false, "", "◆ Lowest BIN: 7");
    }

    @Test
    void starsThatAreMissingHaveACost() {
        assertLines(starred("SCYLLA", 0), DEFAULTS, false);
        assertLines(starred("SCYLLA", 0), DEFAULTS, true,
                "", "◆ Next Star: 200k", "◆ All Stars: 1.6M (3 left)");
        assertLines(starred("SCYLLA", 1), DEFAULTS, true,
                "", "◆ Next Star: 401k", "◆ All Stars: 1.4M (2 left)");
        // The last one is not listed twice, unless it would not be there at all.
        assertLines(starred("SCYLLA", 2), DEFAULTS, true, "", "◆ Next Star: 1M");
        assertLines(
                starred("SCYLLA", 2), DEFAULTS.withLine(PriceLine.NEXT_STAR, line -> line.withShow(Show.NEVER)), true,
                "", "◆ All Stars: 1M (1 left)");
        assertLines(starred("SCYLLA", 3), DEFAULTS, true);
        assertLines(starred("SCYLLA", 8), DEFAULTS, true);

        // The total is left out if a part of it is unknown.
        assertLines(starred("ODD_SWORD", 0), DEFAULTS, true, "", "◆ Next Star: 2,000");
        assertLines(starred("ODD_SWORD", 1), DEFAULTS, true);
    }

    @Test
    void itemsThatAreNotDungeonItemsYetHaveNoStars() {
        assertLines(starred("DRAGON_SWORD", 0), DEFAULTS, true);
        assertEquals("◆ Next Star: 401k", hover(starred("DRAGON_SWORD", 1), DEFAULTS, true).get(1));
        ItemStack converted = starred("DRAGON_SWORD", 0);
        converted.set(DataComponents.LORE, lore("§6§lLEGENDARY DUNGEON SWORD"));
        assertEquals("◆ Next Star: 200k", hover(converted, DEFAULTS, true).get(1));
        converted.set(DataComponents.LORE, lore("§6§lLEGENDARY SWORD"));
        assertLines(converted, DEFAULTS, true);
    }

    @Test
    void motesAreOnlyShownInTheRift() {
        ItemStack stack = item("STICK", 16);
        assertLines(stack, DEFAULTS, false, "", "◆ NPC Sell: 0.25 (x16: 4)");
        place = new Place(true, false);
        assertLines(stack, DEFAULTS, false, "", "◆ NPC Sell: 0.25 (x16: 4)", "◆ Motes Sell: 15 Motes (x16: 240)");
        PriceStyle coins = DEFAULTS.withLook(DEFAULTS.look().withUnit(" coins")).withBurgers(2);
        assertEquals("◆ Motes Sell: 16.5 Motes (x16: 264)", hover(stack, coins, false).getLast());
    }

    @Test
    void shardsAreFoundByTheirAttributeOrName() {
        CompoundTag data = data("ATTRIBUTE_SHARD");
        data.put("attributes", levels("grove_elemental", 1));
        assertLines(item(data, 2), DEFAULTS, false,
                "", "◆ Bazaar Buy: 300 (x2: 600)", "◆ Bazaar Sell: 200 (x2: 400)");
        ItemStack withoutAttribute = item("ATTRIBUTE_SHARD", 1);
        withoutAttribute.set(DataComponents.CUSTOM_NAME, Component.literal("§fGrove Shard"));
        assertEquals("◆ Bazaar Buy: 300", hover(withoutAttribute, DEFAULTS, false).get(1));

        ItemStack inMenu = new ItemStack(Items.STONE);
        inMenu.set(DataComponents.CUSTOM_NAME, Component.literal("§fGrove"));
        inMenu.set(DataComponents.LORE, lore("§7Owned: §b1,200 Shards"));
        assertLines(inMenu, DEFAULTS, false);
        place = new Place(false, true);
        assertEquals("◆ Bazaar Buy: 300 (x1,200: 360k)", hover(inMenu, DEFAULTS, false).get(1));
        inMenu.set(DataComponents.CUSTOM_NAME, Component.literal("Close"));
        assertLines(inMenu, DEFAULTS, false);
    }

    @Test
    void smallTrendsAreSteady() {
        for (var expected : Map.of(100.9, "steady", 99.1, "steady", 112.4, "▲ 12%", 50.0, "▼ 50%").entrySet()) {
            PriceInfo info = new PriceInfo(
                    1, 1, false, null, 0, 0, new Bin(1, expected.getKey(), 100), null, 0, null, Age.NEW, Age.NEW);
            assertEquals(
                    "◆ Price Trend: " + expected.getValue(),
                    PriceLines.build(info, DEFAULTS, HeldKeys.SHIFT, PriceTooltipTest::textWidth).get(4).text().getString());
        }
    }

    @Test
    void unclearItemsHaveNoPrice() {
        CompoundTag book = data("ENCHANTED_BOOK");
        CompoundTag two = levels("sharpness", 7);
        two.putInt("smite", 7);
        book.put("enchantments", two);
        assertNull(PriceKey.of(item(book, 1)));
        for (String id : List.of(
                "POTION", "ABICASE", "PARTY_HAT_SLOTH", "BALLOON_HAT_2024", "BALLOON_HAT_2025", "CAKE_HAT_2026")) {
            assertNull(PriceKey.of(item(id, 1)), id);
        }
        assertNull(PriceKey.of(item("PET", 1)));
        assertNull(PriceKey.of(new ItemStack(Items.STONE)));
        for (String petInfo : List.of("", "x", "[]", "{}", "{\"type\":\"BEE\"}", "{\"type\":\"BEE\",\"tier\":\"NEW\"}")) {
            CompoundTag pet = data("PET");
            pet.putString("petInfo", petInfo);
            assertNull(PriceKey.of(item(pet, 1)), petInfo);
        }
    }

    @Test
    void linesAreReusedUntilSomethingChanges() {
        ItemStack stack = item("HYPERION", 1);
        List<Component> first = hoverLines(stack, DEFAULTS, false);
        assertSame(first.get(1), hoverLines(item("HYPERION", 1), DEFAULTS, false).get(1));
        assertEquals("◆ Lowest BIN: 501M (x2: 1B)", hover(item("HYPERION", 2), DEFAULTS, false).get(1));
        assertEquals(3, hover(stack, DEFAULTS, false).size());
        assertEquals(5, hover(stack, DEFAULTS, true).size());
    }

    @Test
    void saysWhenPricesAreOldOrMissing() {
        ItemStack stack = item("HYPERION", 1);
        offline = true;
        assertLines(stack, DEFAULTS, false, "", "Prices could not be loaded from:", "api.hypixel.net", "scamscreener.creepans.net");

        offline = false;
        now += Duration.ofMinutes(1).toMillis();
        assertEquals(3, hover(stack, DEFAULTS, false).size());

        offline = true;
        now += Duration.ofHours(1).toMillis();
        assertLines(stack, DEFAULTS, false,
                "", "◆ Lowest BIN: 501M", "◆ 7-Day Average: 499M", "⚠ Prices may be outdated");
    }

    @Test
    void saysWhenTheListWithThePriceIsMissing() {
        missing.add("BIN");
        assertLines(item("HYPERION", 1), DEFAULTS, false, "", "Prices could not be loaded from:", "scamscreener.creepans.net");
        // What stars cost is not the price of the item.
        assertLines(starred("SCYLLA", 2), DEFAULTS, true, "", "◆ Next Star: 1M", "Prices could not be loaded from:", "scamscreener.creepans.net");
        // Another list has the price, or this one never does.
        assertLines(item("STICK", 1), DEFAULTS, false, "", "◆ NPC Sell: 0.25");
        assertLines(book(1), DEFAULTS, false);

        PriceStyle withoutNpc = DEFAULTS.withLine(PriceLine.NPC_SELL, line -> line.withShow(Show.NEVER));
        assertLines(item("STICK", 1), withoutNpc, false, "", "Prices could not be loaded from:", "scamscreener.creepans.net");
        PriceStyle npcOnShift = DEFAULTS.withLine(PriceLine.NPC_SELL, line -> line.withShow(Show.ON_SHIFT));
        assertLines(item("STICK", 1), npcOnShift, false);

        missing.clear();
        now += Duration.ofMinutes(1).toMillis();
        assertEquals("◆ Lowest BIN: 501M", hover(item("HYPERION", 1), DEFAULTS, false).get(1));
        assertLines(item("NOT_SOLD", 1), DEFAULTS, false);
    }

    @Test
    void onlyListsThatCanHaveThePriceAreMissed() {
        CompoundTag shard = data("ATTRIBUTE_SHARD");
        shard.put("attributes", levels("grove_elemental", 1));
        missing.addAll(Set.of("George", "shard"));
        assertLines(item("NOT_SOLD", 1), DEFAULTS, false);
        assertLines(item(shard, 1), DEFAULTS, false, "", "Prices could not be loaded from:", "raw.githubusercontent.com");

        CompoundTag pet = data("PET");
        pet.putString("petInfo", "{\"type\":\"BEE\",\"tier\":\"COMMON\"}");
        assertLines(item(pet, 1), DEFAULTS, false, "", "Prices could not be loaded from:", "raw.githubusercontent.com");
        PriceStyle withoutGeorge = DEFAULTS.withLine(PriceLine.GEORGE, line -> line.withShow(Show.NEVER));
        assertLines(item(pet, 1), withoutGeorge, false);
    }

    @Test
    void saysWhenPricesAreStillLoading() {
        ItemStack stack = item("HYPERION", 1);
        downloads = waiting::add;
        assertLines(stack, DEFAULTS, false, "", "Loading prices…");
        assertLines(item("NOT_SOLD", 1), DEFAULTS, false, "", "Loading prices…");

        missing.add("BIN");
        runWaiting();
        assertLines(stack, DEFAULTS, false, "", "Prices could not be loaded from:", "scamscreener.creepans.net");
        assertLines(item("NOT_SOLD", 1), DEFAULTS, false, "", "Prices could not be loaded from:", "scamscreener.creepans.net");

        // The reason stays while it is tried again.
        missing.clear();
        now += Duration.ofMinutes(1).toMillis();
        assertLines(stack, DEFAULTS, false, "", "Prices could not be loaded from:", "scamscreener.creepans.net");
        runWaiting();
        assertEquals("◆ Lowest BIN: 501M", hover(stack, DEFAULTS, false).get(1));
    }

    private void runWaiting() {
        List<Runnable> tasks = List.copyOf(waiting);
        waiting.clear();
        tasks.forEach(Runnable::run);
    }

    private <T> PriceSource<T> source(String name, T prices) {
        return new PriceSource<>(
                name,
                _ -> {
                    if (offline || missing.contains(name)) {
                        throw new IOException("offline");
                    }
                    return new StreamResult<>(prices, Version.NONE, false);
                },
                PriceSource.Store.none(), Duration.ofMinutes(5), task -> downloads.execute(task), Runnable::run, () -> now);
    }

    /** Like the game's font: a space is 4 wide, other characters are 6, and bold ones are 1 wider. */
    private static int textWidth(Component text) {
        int[] width = {0};
        text.getVisualOrderText().accept((_, style, letter) -> {
            width[0] += (letter == ' ' ? 4 : 6) + (style.isBold() ? 1 : 0);
            return true;
        });
        return width[0];
    }

    private static Amounts amounts(boolean one, boolean held, boolean stack) {
        return new Amounts(one, held, stack, false);
    }

    private static ItemStack item(String id, int count) {
        return item(data(id), count);
    }

    private static ItemStack item(CompoundTag data, int count) {
        ItemStack stack = new ItemStack(Items.STONE, count);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return withMaxStack(stack, 64);
    }

    private static ItemStack withMaxStack(ItemStack stack, int maxStack) {
        stack.set(DataComponents.MAX_STACK_SIZE, maxStack);
        return stack;
    }

    private static ItemStack book(int level) {
        CompoundTag data = data("ENCHANTED_BOOK");
        data.put("enchantments", levels("sharpness", level));
        return withMaxStack(item(data, 1), 1);
    }

    private static ItemStack starred(String id, int stars) {
        CompoundTag data = data(id);
        if (stars > 0) {
            data.putInt("upgrade_level", stars);
        }
        return item(data, 1);
    }

    private static ItemLore lore(String line) {
        return new ItemLore(List.of(Component.literal(line)));
    }

    private static CompoundTag data(String id) {
        CompoundTag data = new CompoundTag();
        data.putString("id", id);
        return data;
    }

    private static CompoundTag levels(String name, int level) {
        CompoundTag levels = new CompoundTag();
        levels.putInt(name, level);
        return levels;
    }

    private void assertLines(ItemStack stack, PriceStyle style, boolean shiftDown, String... expected) {
        assertEquals(List.of(expected), hover(stack, style, shiftDown));
    }

    private List<String> hover(ItemStack stack, PriceStyle style, boolean shiftDown) {
        return hoverLines(stack, style, shiftDown).stream().map(Component::getString).toList();
    }

    private List<String> hover(ItemStack stack, PriceStyle style, HeldKeys keys) {
        return hoverLines(stack, style, keys).stream().map(Component::getString).toList();
    }

    private List<Component> hoverLines(ItemStack stack, PriceStyle style, boolean shiftDown) {
        return hoverLines(stack, style, shiftDown ? HeldKeys.SHIFT : HeldKeys.NONE);
    }

    private List<Component> hoverLines(ItemStack stack, PriceStyle style, HeldKeys keys) {
        List<Component> lines = new ArrayList<>();
        feature.append(stack, lines, style, place, keys, now);
        return lines;
    }
}
