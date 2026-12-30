package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLinePath.Section;
import java.util.List;
import org.junit.jupiter.api.Test;

class SlotLinePathTest {

    private static final SlotLineShape STRAIGHT = new SlotLineShape(SlotBindLineStyle.STRAIGHT, 1, false, 4);
    private static final SlotLineShape CURVED = STRAIGHT.withStyle(SlotBindLineStyle.CURVED);

    private static float middleX(Section section) {
        return (section.leftX() + section.rightX()) / 2;
    }

    private static float middleY(Section section) {
        return (section.leftY() + section.rightY()) / 2;
    }

    private static float length(List<Section> strip) {
        float length = 0;
        for (int i = 1; i < strip.size(); i++) {
            length += (float) Math.hypot(
                    middleX(strip.get(i)) - middleX(strip.get(i - 1)), middleY(strip.get(i)) - middleY(strip.get(i - 1)));
        }
        return length;
    }

    @Test
    void goesFromEdgeToEdgeThroughTheMiddle() {
        for (SlotLineShape shape : List.of(STRAIGHT, CURVED)) {
            List<Section> strip = SlotLinePath.between(8, 84, 8, 142, shape, false)
                    .strips(shape, shape.width()).getFirst();
            assertEquals(100, middleY(strip.getFirst()), 0.51f);
            assertEquals(142, middleY(strip.getLast()), 0.51f);
            for (Section section : strip) {
                assertEquals(15.5f, Math.min(section.leftX(), section.rightX()), 0.001f);
                assertEquals(16.5f, Math.max(section.leftX(), section.rightX()), 0.001f);
            }
        }
    }

    @Test
    void widthIsTheSameEverywhere() {
        SlotLineShape thick = CURVED.withWidth(1.7f);
        SlotLinePath path = SlotLinePath.between(8, 84, 152, 142, thick, false);
        for (Section section : path.strips(thick, thick.width()).getFirst()) {
            assertEquals(1.7, Math.hypot(
                    section.leftX() - section.rightX(), section.leftY() - section.rightY()), 0.001);
        }
    }

    @Test
    void curveLeavesAndArrivesVerticallyInBothDirections() {
        List<Section> down = SlotLinePath.between(8, 84, 80, 142, CURVED, false).strips(CURVED, 1).getFirst();
        List<Section> up = SlotLinePath.between(80, 142, 8, 84, CURVED, false).strips(CURVED, 1).getFirst();
        for (List<Section> strip : List.of(down, up)) {
            for (Section end : List.of(strip.getFirst(), strip.getLast())) {
                assertEquals(end.leftY(), end.rightY(), 0.15f);
            }
        }
        assertEquals(middleX(down.getFirst()), middleX(up.getLast()), 0.001f);
        assertEquals(middleY(down.getFirst()), middleY(up.getLast()), 0.001f);
        assertEquals(length(down), length(up), 0.01f);
    }

    @Test
    void dashesFillTheLineEvenly() {
        for (int dash = SlotLineShape.MIN_DASH; dash <= SlotLineShape.MAX_DASH; dash++) {
            for (SlotLineShape shape : List.of(STRAIGHT, CURVED)) {
                SlotLineShape dashed = shape.withDashed(true).withDashLength(dash);
                List<List<Section>> strips = SlotLinePath.between(8, 84, 80, 142, dashed, false)
                        .strips(dashed, dashed.width());
                assertTrue(strips.size() > 1);
                assertEquals(0, strips.getFirst().getFirst().progress(), 0.001f);
                assertEquals(1, strips.getLast().getLast().progress(), 0.001f);
                float first = length(strips.getFirst());
                assertEquals(dash, first, dash * 0.35f);
                strips.forEach(strip -> assertEquals(first, length(strip), 0.1f));
            }
        }
    }

    @Test
    void straightLineIsOnlyCutIntoPiecesForAGradient() {
        assertEquals(2, SlotLinePath.between(8, 84, 80, 142, STRAIGHT, false).strips(STRAIGHT, 1).getFirst().size());
        List<Section> fading = SlotLinePath.between(8, 84, 80, 142, STRAIGHT, true).strips(STRAIGHT, 1).getFirst();
        assertTrue(fading.size() > 20);
    }

    @Test
    void nothingToDrawInsideTheSlot() {
        assertTrue(SlotLinePath.toPoint(8, 84, 18, 90).strips(STRAIGHT, 1).isEmpty());
        assertEquals(1, SlotLinePath.toPoint(8, 84, 60, 90).strips(STRAIGHT, 1).size());
    }

    @Test
    void unusableSettingsAreCorrected() {
        assertEquals(new SlotLineShape(SlotBindLineStyle.STRAIGHT, 0.5f, true, 12), new SlotLineShape(null, 0, true, 99));
        assertEquals(2, STRAIGHT.withWidth(4).width());
        for (int tenths = 5; tenths <= 20; tenths++) { // The slider gets back what it has set.
            assertEquals(tenths, Math.round(STRAIGHT.withWidth(tenths / 10f).width() * 10));
        }
    }

    @Test
    void gradientKeepsBothEndsAndIsBrightInTheMiddle() {
        assertEquals(0xCC55FF55, SlotLineRenderer.mix(0xCC55FF55, 0xEE5555FF, 0));
        assertEquals(0xEE5555FF, SlotLineRenderer.mix(0xCC55FF55, 0xEE5555FF, 1));
        assertEquals(0xDD55BEBE, SlotLineRenderer.mix(0xCC55FF55, 0xEE5555FF, 0.5f));
    }
}
