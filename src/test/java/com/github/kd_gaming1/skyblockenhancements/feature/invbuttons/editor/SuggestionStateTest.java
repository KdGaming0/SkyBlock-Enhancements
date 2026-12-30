package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class SuggestionStateTest {

    private long now;
    private final SuggestionState state = new SuggestionState(Runnable::run, () -> now);
    private final List<CompletableFuture<Suggestions>> requests = new ArrayList<>();

    private void type(String text) {
        state.ask((_, _) -> {
            requests.add(new CompletableFuture<>());
            return requests.getLast();
        }, text, text.length());
    }

    private static List<Suggestion> list(int start, int end, String... texts) {
        StringRange range = StringRange.between(start, end);
        return Stream.of(texts).map(text -> new Suggestion(range, text)).toList();
    }

    private void answer(int request, int start, int end, String... texts) {
        requests.get(request).complete(new Suggestions(StringRange.between(start, end), list(start, end, texts)));
    }

    private static List<String> texts(List<Suggestion> suggestions) {
        return suggestions.stream().map(Suggestion::getText).toList();
    }

    @Test
    void lastAnswerStaysNarrowedUntilTheNextOne() {
        type("/warp ");
        answer(0, 6, 6, "home", "hub", "crystals");

        type("/warp h");
        assertEquals(List.of("home", "hub"), texts(state.shown()));
        assertEquals("/warp hub", state.shown().getLast().apply("/warp h"));
        type("/warp hu");
        assertEquals(List.of("hub"), texts(state.shown()));
        type("/warp h");
        assertEquals(List.of("home", "hub"), texts(state.shown()));

        answer(3, 6, 7, "hub", "howl");
        assertEquals(List.of("hub", "howl"), texts(state.shown()));
        type("/warp hub ");
        assertEquals(List.of(), state.shown());
        assertTrue(state.isWaiting());
    }

    @Test
    void outdatedAndFailedAnswersAreIgnored() {
        type("/warp h");
        type("/warp hu");
        answer(1, 6, 8, "hub");
        answer(0, 6, 7, "home");
        assertEquals(List.of("hub"), texts(state.shown()));

        type("/warp x");
        requests.getLast().completeExceptionally(new IllegalStateException());
        assertEquals(List.of(), state.shown());
        assertFalse(state.isWaiting());

        type("/warp h");
        state.clear();
        answer(3, 6, 7, "hub");
        assertEquals(List.of(), state.shown());
    }

    @Test
    void onlyWaitsForAMoment() {
        type("/warp h");
        assertTrue(state.isWaiting());
        now += SuggestionState.MAX_WAIT_MILLIS;
        assertFalse(state.isWaiting());

        answer(0, 6, 7, "hub"); // Late, but still for this text.
        assertEquals(List.of("hub"), texts(state.shown()));
    }

    @Test
    void whatWasPickedWhileWaitingStaysPicked() {
        type("/warp ");
        answer(0, 6, 6, "home", "hub");
        type("/warp h");
        state.highlight(1);

        answer(1, 6, 7, "garden", "hill", "home", "hub");

        assertEquals("hub", state.shown().get(state.highlighted()).getText());
    }

    @Test
    void whatStartsWithTheTypedWordComesFirst() {
        assertEquals(
                List.of("Hub", "hut", "crystals"),
                texts(SuggestionState.sorted(list(6, 8, "crystals", "Hub", "hut"), "/warp hu", 8)));
    }

    @Test
    void whatIsAlreadyTypedIsNotSuggested() {
        assertEquals(List.of("hub2"), texts(SuggestionState.sorted(list(6, 9, "hub", "hub2"), "/warp hub", 9)));
        assertEquals(List.of("home"), texts(SuggestionState.sorted(list(6, 7, "hub", "home"), "/warp hub now", 7)));
    }

    @Test
    void replacesTheWholeWordAroundTheCursor() {
        Suggestion home = SuggestionState.sorted(list(6, 7, "home"), "/warp hub now", 7).getFirst();

        assertEquals("/warp home now", home.apply("/warp hub now"));
    }

    @Test
    void positionsCountTheSlash() {
        CommandDispatcher<Object> commands = new CommandDispatcher<>();
        commands.register(LiteralArgumentBuilder.literal("warp").then(LiteralArgumentBuilder.literal("hub")));
        StringReader reader = new StringReader("/warp h now");
        reader.skip();

        Suggestions found = commands.getCompletionSuggestions(commands.parse(reader, new Object()), 7).join();

        assertEquals("/warp hub now", found.getList().getFirst().apply("/warp h now"));
    }
}
