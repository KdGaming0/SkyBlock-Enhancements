package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.KeyAmounts.Key;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyleCode.Problem;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyleCode.Result;
import com.github.kd_gaming1.skyblockenhancements.io.ShareCode;
import org.junit.jupiter.api.Test;

class PriceStyleCodeTest {

    private static final PriceStyle SHARED = PriceStyle.DEFAULT
            .withLook(PriceLookPreset.TABLE.look().withSymbol("★").withSourceColors(new LabelColors(1, 2, 3)))
            .withNumbers(NumberLook.DEFAULT.withDigits(4))
            .withAmounts(KeyAmounts.DEFAULT.with(Key.CTRL, new Amounts(false, true, true, true)))
            .withKeyHint(false)
            .withBest(PriceStyle.DEFAULT.best().withOn(false).withText("top"))
            .withWarnPercent(200)
            .withBurgers(3)
            .withLineAt(PriceLine.AGE, 0)
            .withLine(PriceLine.GEORGE, line -> line.withShow(Show.NEVER))
            .withLine(PriceLine.AGE, line -> line.withShow(Show.ALWAYS))
            .withLine(PriceLine.NPC_SELL, line -> line.withShow(Show.WITHOUT_SHIFT).withName("NPC")
                    .withPrice(TextLook.of(1).withItalic(true)));

    private static PriceStyle read(String text) {
        Result result = PriceStyleCode.read(text, PriceStyle.DEFAULT.withBurgers(5));
        assertNull(result.problem());
        return result.style();
    }

    private static void assertProblem(Problem problem, String text) {
        assertEquals(new Result(null, problem), PriceStyleCode.read(text, PriceStyle.DEFAULT));
    }

    private static String codeOf(String json) {
        return ShareCode.pack("SBEPRICE:", json);
    }

    @Test
    void everythingButTheBurgersIsShared() {
        String code = PriceStyleCode.of(SHARED);

        assertTrue(code.startsWith("SBEPRICE:v1:"));
        assertEquals(SHARED.withBurgers(5), read(code));
    }

    @Test
    void aCodeDoesNotSayHowManyBurgersThereAre() {
        PriceStyle style = PriceStyleCode.read(PriceStyleCode.of(SHARED), PriceStyle.DEFAULT).style();
        assertEquals(0, style.burgers());
    }

    @Test
    void findsTheCodeInAMessage() {
        String code = PriceStyleCode.of(SHARED);

        assertEquals(SHARED.withBurgers(5), read("```\n" + code + "\n```"));
        assertEquals(SHARED.withBurgers(5), read("my tooltip (" + code + "), try it"));
    }

    @Test
    void saysWhyACodeCannotBeRead() {
        assertProblem(Problem.NO_CODE, null);
        assertProblem(Problem.NO_CODE, "");
        assertProblem(Problem.NO_CODE, "hello");
        assertProblem(Problem.NO_CODE, "SBEBTN:v1:abcd");
        assertProblem(Problem.UNREADABLE, "SBEPRICE:");
        assertProblem(Problem.UNREADABLE, "SBEPRICE:hello");
        assertProblem(Problem.UNREADABLE, "SBEPRICE:v1:abcd");
        assertProblem(Problem.NEWER_VERSION, "look: SBEPRICE:v2:abcd");
        String code = PriceStyleCode.of(SHARED);
        assertProblem(Problem.UNREADABLE, code.substring(0, code.length() / 2));
    }

    @Test
    void otherJsonIsRefused() {
        assertProblem(Problem.UNREADABLE, codeOf(""));
        assertProblem(Problem.UNREADABLE, codeOf("null"));
        assertProblem(Problem.UNREADABLE, codeOf("[1]"));
        assertProblem(Problem.UNREADABLE, codeOf("hello"));
        assertProblem(Problem.UNREADABLE, codeOf("{\"lines\":3}"));
        assertProblem(Problem.UNREADABLE, codeOf("{\"warnPercent\":\"a\"}"));
        assertProblem(Problem.UNREADABLE, codeOf("{\"lines\":" + "[".repeat(90_000)));
    }

    @Test
    void sizeIsLimited() {
        assertProblem(Problem.TOO_LARGE, codeOf(" ".repeat(50_000_000)));
        assertProblem(Problem.TOO_LARGE, "SBEPRICE:v1:" + "A".repeat(PriceStyleCode.MAX_LENGTH));
    }

    @Test
    void valuesOfOtherPlayersAreCheckedLikeSavedOnes() {
        PriceStyle style = read(codeOf(
                "{\"warnPercent\":9999,\"look\":{\"symbol\":\"§k" + "x".repeat(500) + "\"},\"order\":[\"NEW_LINE\"]}"));

        assertEquals(PriceStyle.MAX_WARN_PERCENT, style.warnPercent());
        assertEquals("k" + "x".repeat(PriceStyle.MAX_TEXT - 1), style.look().symbol());
        assertEquals(PriceStyle.DEFAULT.order(), style.order());
    }
}
