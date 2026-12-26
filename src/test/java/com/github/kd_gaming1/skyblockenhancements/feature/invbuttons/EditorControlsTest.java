package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.EditorControls.Place;
import org.junit.jupiter.api.Test;

class EditorControlsTest {

    private final EditorControls<String> controls = new EditorControls<>();

    /** Every card is a list of {@code key=control}. */
    private void build(String... cards) {
        controls.clear();
        for (String card : cards) {
            controls.beginCard();
            for (String entry : card.split(" ")) {
                String[] parts = entry.split("=");
                controls.add(parts[0], parts[1]);
            }
        }
    }

    @Test
    void controlIsFoundAgainWhenItsValueAndTheRowsBeforeItChange() {
        build("scope=old_scope reset=old_reset", "size=old_size");
        Place scope = controls.placeOf("old_scope");
        Place size = controls.placeOf("old_size");

        build("scope=new_scope menu=added reset=new_reset", "size=new_size");
        assertEquals("new_scope", controls.at(scope));
        assertEquals("new_size", controls.at(size));
    }

    @Test
    void sameKeyInAnotherCardIsAnotherControl() {
        build("scope=a remove=a1", "scope=b remove=b1");
        Place second = controls.placeOf("b");
        Place removed = controls.placeOf("a1");

        build("scope=a", "scope=b remove=b1");
        assertEquals("b", controls.at(second));
        assertEquals("a", controls.at(removed));
    }

    @Test
    void removingAListEntryKeepsThePlaceInTheList() {
        build("scope=s remove=r1 remove=r2 remove=r3 choose=c");
        Place middle = controls.placeOf("r2");
        Place last = controls.placeOf("r3");

        build("scope=s remove=r1 remove=r3 choose=c");
        assertEquals("r3", controls.at(middle));
        assertEquals("r3", controls.at(last));
    }

    @Test
    void controlThatIsGoneGivesTheOneBeforeIt() {
        build("style=s size=z reset=r");
        Place reset = controls.placeOf("r");
        Place first = controls.placeOf("s");

        build("style=s size=z");
        assertEquals("z", controls.at(reset));

        controls.clear();
        assertNull(controls.at(reset));
        assertNull(controls.at(first));
    }

    @Test
    void toolbarComesBeforeTheFirstCard() {
        controls.add("grid", "g");
        controls.beginCard();
        controls.add("label", "l");
        assertTrue(controls.placeOf("g").isInToolbar());
        Place label = controls.placeOf("l");
        assertFalse(label.isInToolbar());

        // A sidebar control that is gone does not move the focus to the toolbar.
        controls.clear();
        controls.add("grid", "g");
        assertNull(controls.at(label));
    }

    @Test
    void unknownControlsAndKeysGiveNull() {
        build("label=l");
        assertNull(controls.placeOf("other"));
        assertNull(controls.find("other"));
        assertEquals("l", controls.find("label"));
    }
}
