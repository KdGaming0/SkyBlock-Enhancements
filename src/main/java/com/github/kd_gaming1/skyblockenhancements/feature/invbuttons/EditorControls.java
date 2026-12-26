package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import java.util.ArrayList;
import java.util.List;

/**
 * The controls of the editor's toolbar and then its sidebar, in order, so one can be found again after a
 * rebuild. They go by a key, because the text of a control often is its value.
 */
final class EditorControls<T> {

    private record Entry<T>(int card, String key, T control) {}

    /** {@code occurrence} tells controls with the same key in the same card apart, such as in a list. */
    record Place(int card, String key, int occurrence, int index) {

        boolean isInToolbar() {
            return card == TOOLBAR;
        }
    }

    private static final int TOOLBAR = 0;

    private final List<Entry<T>> entries = new ArrayList<>();
    /** The toolbar's controls come before the first card, and so are in {@link #TOOLBAR}. */
    private int card;

    void clear() {
        entries.clear();
        card = TOOLBAR;
    }

    /** Keys only have to be unique within a card. */
    void beginCard() {
        card++;
    }

    void add(String key, T control) {
        entries.add(new Entry<>(card, key, control));
    }

    /** The first control with this key in any card, or null. */
    T find(String key) {
        for (Entry<T> entry : entries) {
            if (entry.key().equals(key)) {
                return entry.control();
            }
        }
        return null;
    }

    /** Null if the control is not one of these. */
    Place placeOf(T control) {
        for (int i = 0; i < entries.size(); i++) {
            Entry<T> entry = entries.get(i);
            if (entry.control().equals(control)) {
                int occurrence = matching(entries.subList(0, i), entry.card(), entry.key()).size();
                return new Place(entry.card(), entry.key(), occurrence, i);
            }
        }
        return null;
    }

    /**
     * The control that is now at a place from before the rebuild. If it is gone, such as a Reset button
     * after pressing it, this is the closest one of the same kind, or else the one before it in the same card.
     * Null if there is none of these.
     */
    T at(Place place) {
        List<Entry<T>> same = matching(entries, place.card(), place.key());
        if (!same.isEmpty()) {
            return same.get(Math.min(place.occurrence(), same.size() - 1)).control();
        }
        int before = Math.min(place.index(), entries.size()) - 1;
        return before >= 0 && entries.get(before).card() == place.card() ? entries.get(before).control() : null;
    }

    private static <T> List<Entry<T>> matching(List<Entry<T>> entries, int card, String key) {
        return entries.stream().filter(entry -> entry.card() == card && entry.key().equals(key)).toList();
    }
}
