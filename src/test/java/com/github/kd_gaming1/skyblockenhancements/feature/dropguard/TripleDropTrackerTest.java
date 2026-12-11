package com.github.kd_gaming1.skyblockenhancements.feature.dropguard;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TripleDropTrackerTest {

    @Test
    void allowsOnThirdPressWithinWindowAndResets() {
        AtomicLong now = new AtomicLong(10_000L);
        TripleDropTracker tracker = new TripleDropTracker(1000L, 3, now::get);

        assertEquals(2, tracker.recordAttempt("uuid:abc"));
        now.addAndGet(300L);
        assertEquals(1, tracker.recordAttempt("uuid:abc"));
        now.addAndGet(300L);
        assertEquals(0, tracker.recordAttempt("uuid:abc"));

        // Next press starts a fresh cycle
        now.addAndGet(100L);
        assertEquals(2, tracker.recordAttempt("uuid:abc"));
    }

    @Test
    void resetsWhenWindowExpiresBetweenPresses() {
        AtomicLong now = new AtomicLong(10_000L);
        TripleDropTracker tracker = new TripleDropTracker(1000L, 3, now::get);

        assertEquals(2, tracker.recordAttempt("uuid:abc"));
        now.addAndGet(1000L); // inclusive boundary: still within window
        assertEquals(1, tracker.recordAttempt("uuid:abc"));

        now.addAndGet(1001L); // expired
        assertEquals(2, tracker.recordAttempt("uuid:abc"));
    }

    @Test
    void resetsWhenSwitchingToDifferentItemKey() {
        AtomicLong now = new AtomicLong(10_000L);
        TripleDropTracker tracker = new TripleDropTracker(1000L, 3, now::get);

        assertEquals(2, tracker.recordAttempt("uuid:item1"));
        now.addAndGet(100L);
        assertEquals(1, tracker.recordAttempt("uuid:item1"));
        now.addAndGet(100L);
        assertEquals(2, tracker.recordAttempt("uuid:item2"));
        now.addAndGet(100L);
        assertEquals(2, tracker.recordAttempt("uuid:item1"));
    }
}
