package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BiFunction;
import java.util.function.LongSupplier;

/**
 * What {@link SuggestionList} shows. A server can take a moment to answer, so until then the last answer
 * stays, without what no longer fits the text.
 */
final class SuggestionState {

    /** Some answers never come, for example if a command asks the server for two things at once. */
    static final long MAX_WAIT_MILLIS = 500;

    private final Executor clientThread;
    private final LongSupplier clock;

    private List<Suggestion> shown = List.of();
    private int highlighted;

    private List<Suggestion> answer = List.of();
    private String answeredText = "";

    /** Counts up, to ignore the answer for a text that has changed since. */
    private int request;
    private boolean waiting;
    private long waitingSince;

    SuggestionState(Executor clientThread, LongSupplier clock) {
        this.clientThread = clientThread;
        this.clock = clock;
    }

    List<Suggestion> shown() {
        return shown;
    }

    int highlighted() {
        return highlighted;
    }

    void highlight(int index) {
        highlighted = Math.clamp(index, 0, Math.max(0, shown.size() - 1));
    }

    boolean isWaiting() {
        return waiting && clock.getAsLong() - waitingSince < MAX_WAIT_MILLIS;
    }

    void clear() {
        request++;
        waiting = false;
        shown = List.of();
        highlighted = 0;
        answer = List.of();
        answeredText = "";
    }

    void ask(BiFunction<String, Integer, CompletableFuture<Suggestions>> source, String text, int cursor) {
        int asked = ++request;
        shown = narrowed(answer, answeredText, text, cursor);
        highlighted = 0;
        waiting = true;
        waitingSince = clock.getAsLong();
        // The answer can come on another thread.
        source.apply(text, cursor).whenComplete((found, error) -> clientThread.execute(() -> {
            if (asked == request) {
                waiting = false;
                answer = error == null ? found.getList() : List.of();
                answeredText = text;
                showAnswer(sorted(answer, text, cursor));
            }
        }));
    }

    /** What was picked with the arrow keys or the mouse in the meantime stays picked. */
    private void showAnswer(List<Suggestion> suggestions) {
        String picked = highlighted > 0 ? shown.get(highlighted).getText() : null;
        shown = suggestions;
        highlighted = 0;
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).getText().equals(picked)) {
                highlighted = i;
            }
        }
    }

    /** What starts with the typed word comes first, since a server can also suggest other things. */
    static List<Suggestion> sorted(List<Suggestion> found, String text, int cursor) {
        List<Suggestion> matching = new ArrayList<>();
        List<Suggestion> others = new ArrayList<>();
        for (Suggestion suggestion : found) {
            Suggestion updated = forWord(suggestion, text, cursor);
            if (!updated.apply(text).equals(text)) {
                (matches(updated, text, cursor) ? matching : others).add(updated);
            }
        }
        matching.addAll(others);
        return List.copyOf(matching);
    }

    /** The suggestions for an earlier text that still fit, which are none once another word is typed. */
    static List<Suggestion> narrowed(List<Suggestion> found, String earlierText, String text, int cursor) {
        List<Suggestion> fitting = found.stream()
                .filter(suggestion -> {
                    int start = suggestion.getRange().getStart();
                    return start <= cursor
                            && text.regionMatches(0, earlierText, 0, start)
                            && matches(suggestion, text, cursor);
                })
                .toList();
        return sorted(fitting, text, cursor);
    }

    private static boolean matches(Suggestion suggestion, String text, int cursor) {
        String word = text.substring(Math.min(suggestion.getRange().getStart(), cursor), cursor);
        return suggestion.getText().toLowerCase(Locale.ROOT).startsWith(word.toLowerCase(Locale.ROOT));
    }

    /** Replaces the whole word. Otherwise, its part behind the cursor would stay behind the suggestion. */
    private static Suggestion forWord(Suggestion suggestion, String text, int cursor) {
        int end = cursor;
        while (end < text.length() && !Character.isWhitespace(text.charAt(end))) {
            end++;
        }
        int start = Math.min(suggestion.getRange().getStart(), cursor);
        return new Suggestion(StringRange.between(start, end), suggestion.getText(), suggestion.getTooltip());
    }
}
