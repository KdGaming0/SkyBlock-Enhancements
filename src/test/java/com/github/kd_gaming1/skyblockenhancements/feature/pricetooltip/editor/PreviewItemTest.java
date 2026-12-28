package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceLines;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceData;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bazaar;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bin;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.ItemInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceSource;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.HeldKeys;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.StreamResult;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Version;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PreviewItemTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (Item item : List.of(
                Items.PAPER, Items.DIAMOND, Items.IRON_SWORD, Items.PLAYER_HEAD, Items.STICK, Items.STONE)) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
        }
    }

    @Test
    void examplesNeverChange() {
        PriceData data = data();
        data.refreshIfDue(PriceStyle.DEFAULT);
        for (PriceExample example : PriceExample.values()) {
            assertSame(example.info, example.info(data, 0));
        }
    }

    @Test
    void oneExampleShowsEveryLine() {
        PriceStyle style = PriceStyle.DEFAULT
                .withLineAt(PriceLine.AGE, 0)
                .withLine(PriceLine.LOWEST_BIN, own -> own.withShow(Show.WITHOUT_SHIFT));
        for (boolean shift : new boolean[] {false, true}) {
            assertEquals(style.order(), linesOfAll(style, shift));
        }
        PriceStyle disabled = style.withLine(PriceLine.GEORGE, own -> own.withShow(Show.NEVER));
        assertEquals(style.order(), linesOfAll(disabled, false));
    }

    @Test
    void disabledLinesAreNotTheBestSale() {
        PriceStyle style = PriceStyle.DEFAULT;
        assertTrue(textOfAll(style).contains("best"));
        assertFalse(textOfAll(style.withLine(PriceLine.NPC_SELL, own -> own.withShow(Show.NEVER))).contains("best"));
    }

    private static String textOfAll(PriceStyle style) {
        return String.join("\n", strings(rowsOfAll(style, false).stream().map(PriceLines.Row::text).toList()));
    }

    private static List<PriceLine> linesOfAll(PriceStyle style, boolean shift) {
        return rowsOfAll(style, shift).stream().map(PriceLines.Row::line).filter(Objects::nonNull).toList();
    }

    private static List<PriceLines.Row> rowsOfAll(PriceStyle style, boolean shift) {
        return PriceLines.build(
                PriceExample.ALL_LINES.info, style, shift ? HeldKeys.SHIFT : HeldKeys.NONE, style.order(),
                text -> text.getString().length());
    }

    @Test
    void heldItemsHaveRealPrices() {
        PriceData data = data();
        ItemStack stack = new ItemStack(Items.STONE, 3);
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "HYPERION");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.MAX_STACK_SIZE, 16);
        HeldItem held = new HeldItem(stack, false);
        assertTrue(held.canHavePrices());
        assertNull(held.info(data, 0)); // Not downloaded yet.

        data.refreshIfDue(PriceStyle.DEFAULT);
        assertEquals(100, held.info(data, 0).bin().price());
        assertEquals(3, held.info(data, 0).amount());
        assertEquals(16, held.info(data, 0).maxStack());
        for (ItemStack unpriced : List.of(ItemStack.EMPTY, new ItemStack(Items.STONE))) {
            assertFalse(new HeldItem(unpriced, false).canHavePrices());
            assertNull(new HeldItem(unpriced, false).info(data, 0));
        }
    }

    @Test
    void longLoreKeepsItsStartAndEnd() {
        List<Component> text = IntStream.range(0, 10).<Component>mapToObj(i -> Component.literal("" + i)).toList();
        assertSame(text, PreviewItem.shorten(text, 10));
        assertEquals(List.of("0", "1", "2", "§8…", "9"), strings(PreviewItem.shorten(text, 5)));
        assertEquals(List.of("0", "1"), strings(PreviewItem.shorten(text, 2)));
        assertEquals(List.of("0"), strings(PreviewItem.shorten(text, -3)));
        assertEquals(List.of(), PreviewItem.shorten(List.of(), -3));
    }

    private static List<String> strings(List<Component> text) {
        return text.stream().map(Component::getString).toList();
    }

    private static PriceData data() {
        return new PriceData(
                source(Map.of("GEM", new Bazaar(2, 1, 1, 1))), source(Map.of("HYPERION", new Bin(100, 90, 80))),
                source(Map.of("GEM", new ItemInfo(3, 0, null, false))), source(Map.of("BEE;0", 5.0)),
                source(Map.of("Grove", "SHARD_GROVE")));
    }

    private static <T> PriceSource<T> source(T prices) {
        return new PriceSource<>(
                "test", _ -> new StreamResult<>(prices, Version.NONE, false),
                PriceSource.Store.none(), Duration.ofMinutes(5), Runnable::run, Runnable::run, () -> 0);
    }
}
