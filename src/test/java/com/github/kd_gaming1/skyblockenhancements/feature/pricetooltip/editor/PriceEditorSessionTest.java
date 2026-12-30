package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import java.util.List;
import org.junit.jupiter.api.Test;

class PriceEditorSessionTest {

    @Test
    void linesMoveAmongTheListedOnes() {
        PriceEditorSession session = new PriceEditorSession(PriceStyle.DEFAULT);
        session.edit(style -> style.withLine(PriceLine.BAZAAR_SELL, own -> own.withShow(Show.NEVER)));
        assertEquals(2, session.disabledCount()); // The age is disabled by default.
        assertEquals(session.style().order(), session.listedLines());

        session.setDisabledHidden(true);
        assertFalse(session.listedLines().contains(PriceLine.BAZAAR_SELL));
        for (int index : new int[] {1, 0, 4}) { // Down past the hidden one, back up, and further down.
            session.moveLine(session.listedLines().indexOf(PriceLine.BAZAAR_BUY), index);
            assertEquals(index, session.listedLines().indexOf(PriceLine.BAZAAR_BUY));
        }

        session.select(PriceLine.BAZAAR_SELL);
        assertTrue(session.listedLines().contains(PriceLine.BAZAAR_SELL));
        assertFalse(session.listedLines().contains(PriceLine.AGE));
    }

    @Test
    void undoTreatsTypingAndDraggingAsOneStep() {
        PriceEditorSession session = new PriceEditorSession(PriceStyle.DEFAULT);
        for (String typed : List.of("c", "co", "coi")) {
            session.type("unit", style -> style.withLook(style.look().withUnit(typed)));
        }
        int last = session.listedLines().indexOf(PriceLine.AGE);
        session.previewMove(last, 3);
        assertEquals(3, session.listedLines().indexOf(PriceLine.AGE));
        session.previewMove(last, 0);
        session.moveLine(last, 0);
        session.previewMove(0, 5);
        session.previewMove(0, 0); // Taken back
        assertEquals(PriceLine.AGE, session.style().order().getFirst());

        session.history().undo();
        assertEquals(PriceLine.AGE, session.style().order().getLast());
        assertEquals("coi", session.style().look().unit());
        session.history().undo();
        assertEquals(PriceStyle.DEFAULT, session.style());
        assertFalse(session.history().canUndo());
        assertFalse(session.history().isDirty());
    }
}
