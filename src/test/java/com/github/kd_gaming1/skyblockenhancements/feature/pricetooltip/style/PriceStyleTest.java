package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.KeyAmounts.Key;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine.Source;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PriceStyleTest {

    @TempDir
    private Path folder;

    @Test
    void everythingIsSaved() {
        PriceStyle style = PriceStyle.DEFAULT
                .withLook(PriceLookPreset.COLOR.look().withSourceColors(new LabelColors(1, 2, 3)))
                .withNumbers(NumberLook.DEFAULT.withDigits(4))
                .withAmounts(KeyAmounts.DEFAULT.with(Key.CTRL, new Amounts(false, true, true, true)))
                .withKeyHint(false)
                .withBest(PriceStyle.DEFAULT.best().withOn(false).withText("top"))
                .withWarnPercent(200)
                .withBurgers(3)
                .withLineAt(PriceLine.AGE, 0)
                .withLine(PriceLine.NPC_SELL, line -> line.withShow(Show.WITHOUT_SHIFT).withName("NPC")
                        .withPrice(TextLook.of(1).withItalic(true)).withTotal(TextLook.of(2)).withAmounts(KeyAmounts.DEFAULT));
        store().save(style);
        AtomicFiles.awaitWrites();

        assertEquals(style, store().get());
    }

    @Test
    void missingAndUnknownPartsBecomeTheirDefaults() throws IOException {
        write("{}");
        assertEquals(PriceStyle.DEFAULT, store().get());

        write("""
                {"look":{"label":{"color":255},"afterLabel":"a\u00a7b"},"numbers":{"separators":"NEW"},
                 "order":["AGE","NEW_LINE","NEWER_LINE","AGE"],"totals":"OLD","amounts":{"shift":{"stack":true},"alt":{}},"warnPercent":9999,
                 "lines":{"AGE":{"show":"NEW","name":"Old"},"NEW_LINE":{"show":"NEVER"},
                          "NEWER_LINE":{"show":"NEVER"},"NPC_SELL":null}}
                """);
        PriceStyle style = store().get();
        assertEquals(255, style.look().label().color());
        assertEquals("ab", style.look().afterLabel());
        assertEquals(PriceStyle.DEFAULT.look().price(), style.look().price());
        assertEquals(NumberLook.DEFAULT, style.numbers());
        assertEquals(PriceLine.AGE, style.order().getFirst());
        assertEquals(PriceLine.values().length, style.order().size());
        assertEquals(KeyAmounts.DEFAULT.with(Key.SHIFT, new Amounts(false, false, true, false)), style.amounts());
        assertTrue(style.keyHint());
        assertEquals(PriceStyle.MAX_WARN_PERCENT, style.warnPercent());
        assertEquals(Show.NEVER, style.line(PriceLine.AGE).show());
        assertEquals("Old", style.line(PriceLine.AGE).name());
    }

    @Test
    void aBrokenFileIsKeptAside() throws IOException {
        write("{\"look\":");
        assertEquals(PriceStyle.DEFAULT, store().get());
        assertTrue(Files.exists(folder.resolve("price_tooltip.json.corrupt")));
    }

    @Test
    void aFileThatIsNotTextIsKeptAside() throws IOException {
        Path file = folder.resolve("price_tooltip.json");
        byte[] notText = {(byte) 0xFF, (byte) 0xFE, 0};
        Files.write(file, notText);
        PriceStyleStore store = store();
        store.save(store.get().withWarnPercent(200));
        AtomicFiles.awaitWrites();

        assertArrayEquals(notText, Files.readAllBytes(folder.resolve("price_tooltip.json.corrupt")));
        assertEquals(200, store().get().warnPercent());
    }

    @Test
    void aBrokenFileIsNotOverwrittenUntilItIsAside() throws IOException {
        write("{\"look\":");
        // A folder with something in it cannot be replaced.
        Path blocker = Files.createDirectories(folder.resolve("price_tooltip.json.corrupt/blocker"));
        PriceStyleStore store = store();
        store.save(store.get().withWarnPercent(200));
        AtomicFiles.awaitWrites();
        assertEquals("{\"look\":", Files.readString(folder.resolve("price_tooltip.json")));

        Files.delete(blocker);
        store.save(store.get());
        AtomicFiles.awaitWrites();
        assertEquals("{\"look\":", Files.readString(folder.resolve("price_tooltip.json.corrupt")));
        assertEquals(200, store().get().warnPercent());
    }

    @Test
    void anUnreadableFileIsLeftAlone() throws IOException {
        Path file = Files.createDirectory(folder.resolve("price_tooltip.json"));
        PriceStyleStore store = store();
        store.save(store.get().withWarnPercent(200));
        AtomicFiles.awaitWrites();

        assertTrue(Files.isDirectory(file));
        assertFalse(Files.exists(folder.resolve("price_tooltip.json.corrupt")));
    }

    @Test
    void looksAreRecognizedUntilSomethingChanges() {
        assertEquals(PriceLookPreset.COLOR, PriceLookPreset.of(PriceStyle.DEFAULT));
        for (PriceLookPreset preset : PriceLookPreset.values()) {
            // Neither the order nor the names are part of the look.
            PriceStyle style = preset.applyTo(PriceStyle.DEFAULT)
                    .withLineAt(PriceLine.AGE, 0)
                    .withLine(PriceLine.SPREAD, line -> line.withName("Gap").withShow(Show.ALWAYS));
            assertEquals(preset, PriceLookPreset.of(style));
            assertNull(PriceLookPreset.of(
                    style.withLine(PriceLine.SPREAD, line -> line.withPrice(TextLook.of(123)))));
        }
    }

    @Test
    void labelsCanBeChangedInEveryLook() {
        for (PriceLookPreset preset : PriceLookPreset.values()) {
            PriceStyle style = preset.applyTo(PriceStyle.DEFAULT);
            PriceStyle colored = style.withLook(
                    style.look().withLabel(style.look().label().withColor(0x123456)).withLabelsByKind(false));
            PriceStyle italic = style.withLook(style.look().withLabel(style.look().label().withItalic(true)));
            for (PriceLine line : PriceLine.values()) {
                assertEquals(0x123456, colored.labelOf(line).color());
                assertEquals(style.labelOf(line).withItalic(true), italic.labelOf(line));
                assertFalse(style.line(line).hasOwnLook());
            }
        }
        PriceStyle byKind = PriceLookPreset.COLOR.applyTo(PriceStyle.DEFAULT);
        assertNotEquals(byKind.labelOf(PriceLine.NPC_SELL), byKind.labelOf(PriceLine.BAZAAR_SELL));
    }

    @Test
    void labelsCanHaveTheirOwnColorForEachSource() throws IOException {
        LabelColors colors = LabelColors.DEFAULT.withBazaar(1).withAuction(2).withNpc(3);
        PriceStyle style = PriceStyle.DEFAULT.withLook(PriceStyle.DEFAULT.look().withSourceColors(colors));
        assertEquals(1, style.labelOf(PriceLine.BAZAAR_BUY).color());
        assertEquals(2, style.labelOf(PriceLine.LOWEST_BIN).color());
        assertEquals(3, style.labelOf(PriceLine.NPC_SELL).color());
        assertEquals(3, style.labelOf(PriceLine.GEORGE).color());

        // Neither choice forgets the colors of the other.
        PriceStyle one = style.withLook(style.look().withLabelsByKind(false).withLabel(TextLook.of(4)));
        assertEquals(4, one.labelOf(PriceLine.BAZAAR_BUY).color());
        PriceStyle again = one.withLook(one.look().withLabelsByKind(true));
        assertEquals(1, again.labelOf(PriceLine.BAZAAR_BUY).color());
        assertEquals(4, again.look().label().color());

        // The color picker adds full opacity, which must not count as a change.
        assertEquals(LabelColors.DEFAULT, colors.withBazaar(0xFF55FFFF).withAuction(0xFFFF55FF).withNpc(0xFF55FF55));

        // Files from before these colors could be changed.
        write("{\"look\":{\"labelsByKind\":true}}");
        assertEquals(LabelColors.DEFAULT, store().get().look().sourceColors());
    }

    @Test
    void anotherLookReplacesTheColorsOfSingleLinesOnly() {
        PriceStyle style = PriceStyle.DEFAULT
                .withLine(PriceLine.AGE, line -> line.withName("Old").withLabel(TextLook.of(5)))
                .withLook(PriceStyle.DEFAULT.look().withHeading(
                        PriceStyle.DEFAULT.look().heading().withText("Worth")));
        PriceStyle table = PriceLookPreset.TABLE.applyTo(style);

        assertNull(table.line(PriceLine.AGE).label());
        assertEquals("Old", table.line(PriceLine.AGE).name());
        assertEquals("Worth", table.look().heading().text());
        assertTrue(table.look().heading().on());
    }

    @Test
    void changingALineBackMakesItFollowAllLinesAgain() {
        PriceStyle style = PriceStyle.DEFAULT;
        PriceLine line = PriceLine.NPC_SELL;
        TextLook label = style.labelOf(line); // Has the color of its source.
        TextLook price = style.priceOf(line);
        TextLook total = style.totalOf(line);
        PriceStyle custom = style.withLine(line, l -> l
                .withLabel(label.withBold(true)).withPrice(price.withColor(1)).withTotal(total.withItalic(true))
                .withAmounts(KeyAmounts.DEFAULT.with(Key.SHIFT, KeyAmounts.DEFAULT.normal())));
        assertTrue(custom.line(line).hasOwnLook());

        PriceStyle partly = custom.withLine(line, l -> l.withLabel(label).withPrice(price));
        assertTrue(partly.line(line).hasOwnLook());
        PriceStyle back = partly.withLine(line, l -> l.withTotal(total).withAmounts(KeyAmounts.DEFAULT));
        assertFalse(back.line(line).hasOwnLook());
        assertEquals(style, back);
        assertEquals(1, back.withLook(back.look().withPrice(TextLook.of(1))).priceOf(line).color());
    }

    @Test
    void theLookOfOneLineCanBeUsedForAll() {
        TextLook red = TextLook.of(0xFF0000).withBold(true);
        PriceStyle style = PriceLookPreset.COLOR.applyTo(PriceStyle.DEFAULT)
                .withLine(PriceLine.AGE, line -> line.withName("Old").withPrice(TextLook.of(5)))
                .withLine(PriceLine.GEORGE, line -> line.withTotal(red));
        PriceStyle totals = style.withLookOfLine(PriceLine.GEORGE);
        PriceStyle labels = style.withLine(PriceLine.GEORGE, line -> line.withLabel(red)).withLookOfLine(PriceLine.GEORGE);
        for (PriceLine line : PriceLine.values()) {
            assertFalse(totals.line(line).hasOwnLook());
            assertEquals(red, totals.totalOf(line));
            assertEquals(style.look().price(), totals.priceOf(line));
            assertEquals(style.labelOf(line), totals.labelOf(line)); // Still by kind.
            assertEquals(red, labels.labelOf(line));
        }
        assertEquals("Old", totals.line(PriceLine.AGE).name());
    }

    @Test
    void theAmountsOfOneLineCanBeUsedForAll() {
        Amounts each = new Amounts(true, false, false, false);
        KeyAmounts onlyEach = new KeyAmounts(each, each, each);
        KeyAmounts exact = new KeyAmounts(
                exact(KeyAmounts.DEFAULT.normal()), exact(KeyAmounts.DEFAULT.shift()), exact(KeyAmounts.DEFAULT.ctrl()));
        PriceStyle style = PriceStyle.DEFAULT
                .withLine(PriceLine.NPC_SELL, line -> line.withAmounts(onlyEach).withName("NPC"))
                .withLine(PriceLine.VOLUME, line -> line.withAmounts(exact));

        PriceStyle prices = style.withAmountsOfLine(PriceLine.NPC_SELL);
        assertEquals(onlyEach, prices.amounts());
        for (PriceLine line : PriceLine.values()) {
            assertNull(prices.line(line).amounts());
        }
        assertEquals("NPC", prices.line(PriceLine.NPC_SELL).name());

        // The volume has no price, so the others keep which ones they show.
        PriceStyle format = style.withAmountsOfLine(PriceLine.VOLUME);
        assertEquals(exact, format.amounts());
        assertNull(format.line(PriceLine.VOLUME).amounts());
        assertEquals(new KeyAmounts(exact(each), exact(each), exact(each)), format.amountsOf(PriceLine.NPC_SELL));
    }

    private static Amounts exact(Amounts amounts) {
        return amounts.withFullNumbers(true);
    }

    @Test
    void linesMoveToTheClosestPlace() {
        PriceStyle style = PriceStyle.DEFAULT.withLineAt(PriceLine.BAZAAR_BUY, 2);
        assertEquals(
                List.of(PriceLine.BAZAAR_SELL, PriceLine.LOWEST_BIN, PriceLine.BAZAAR_BUY), style.order().subList(0, 3));
        assertEquals(PriceLine.BAZAAR_BUY, style.withLineAt(PriceLine.BAZAAR_BUY, 99).order().getLast());
        assertEquals(PriceStyle.DEFAULT, style.withLineAt(PriceLine.BAZAAR_BUY, -1));
    }

    @Test
    void hiddenLinesNeedNoList() {
        PriceStyle style = PriceStyle.DEFAULT;
        for (PriceLine line : PriceLine.values()) {
            if (line.source == Source.BINS) {
                assertTrue(style.uses(Source.BINS));
                style = style.withLine(line, own -> own.withShow(Show.NEVER));
            }
        }
        assertFalse(style.uses(Source.BINS));
        assertTrue(style.uses(Source.BAZAAR));
    }

    private void write(String json) throws IOException {
        Files.writeString(folder.resolve("price_tooltip.json"), json);
    }

    private PriceStyleStore store() {
        return new PriceStyleStore(folder.resolve("price_tooltip.json"), () -> {});
    }
}
