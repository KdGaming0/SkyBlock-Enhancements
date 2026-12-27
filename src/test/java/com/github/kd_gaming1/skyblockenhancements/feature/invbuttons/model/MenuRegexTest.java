package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.MenuRegex.Runner;
import java.time.Duration;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class MenuRegexTest {

    private static final Duration LIMIT = Duration.ofSeconds(10);

    /** Reads nothing, so only the time limit helps. Takes many seconds in the background, but does end. */
    private static MenuRegex endless(Runner runner) {
        return new MenuRegex("(|)".repeat(26) + "(?!)", runner);
    }

    @Test
    void expressionThatReadsNothingIsGivenUp() {
        Runner runner = new Runner(100, 3);
        MenuRegex endless = endless(runner);

        assertTimeoutPreemptively(LIMIT, () -> {
            assertFalse(endless.matches("Bazaar"));
            assertFalse(endless.matches("Bank")); // Still busy, so this does not start another search.
        });
        assertTrue(new MenuRegex("^bank", runner).matches("Bank Account"));
    }

    @Test
    void tooDeepExpressionDoesNotMatch() {
        MenuRegex deep = new MenuRegex("(?:|a|b){1000000}c", new Runner(5_000, 3));

        assertTimeoutPreemptively(LIMIT, () -> assertFalse(deep.matches("Bazaar")));
    }

    private static boolean workUntil(AtomicBoolean release) {
        while (!release.get()) {
            Thread.onSpinWait();
        }
        return true;
    }

    @Test
    void lagDoesNotCountAsATimeout() throws Exception {
        Runner runner = new Runner(50, 1);

        Future<Boolean> stuck = runner.run(() -> {
            Thread.sleep(150);
            return true;
        }, "a");

        assertTrue(stuck.isDone());
        assertTrue(stuck.get());
        assertTrue(new MenuRegex("^bank", runner).matches("Bank"));
    }

    @Test
    void stopsAfterTooManyTimeoutsAndKeepsTheAnswerPerTitle() throws Exception {
        AtomicBoolean release = new AtomicBoolean();
        Runner runner = new Runner(50, 2);
        MenuRegex bank = new MenuRegex("^bank", runner);
        assertTrue(bank.matches("Bank"));

        Future<Boolean> first = runner.run(() -> workUntil(release), "a");
        assertFalse(first.isDone());
        assertTrue(new MenuRegex("^bank", runner).matches("Bank"));
        runner.run(() -> workUntil(release), "b");
        release.set(true);

        assertTrue(first.get());
        assertFalse(new MenuRegex("^bank", runner).matches("Bank"));
        assertTrue(bank.matches("Bank"));
    }

    @Test
    void shortExpressionsFromPresetsCannotFreezeTheGame() {
        for (String text : new String[] {"." + "$?".repeat(40) + "^", "(^){2147483647}".repeat(4) + "x"}) {
            MenuRegex slow = new MenuRegex(text, new Runner(100, 3));
            assertTrue(slow.isValid());
            assertTimeoutPreemptively(LIMIT, () -> assertFalse(slow.matches("Bazaar")), text);
        }
    }

    @Test
    void titlesAskedForDuringASlowSearchAreSearchedLater() {
        // Finds "Bank" at once, but needs a while to give up on anything else.
        MenuRegex regex = new MenuRegex("^bank|" + "(|)".repeat(22) + "(?!)", new Runner(20, 3));

        assertTimeoutPreemptively(LIMIT, () -> {
            assertFalse(regex.matches("Bazaar"));
            assertFalse(regex.matches("Bank"));
            assertFalse(regex.matches("Bank"));
            while (!regex.matches("Bank (1/2)")) {
                Thread.sleep(10);
                regex.matches("Bank");
            }
            assertTrue(regex.matches("Bank"));
        });
    }
}
