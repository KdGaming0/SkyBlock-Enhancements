package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kdgaming0.enhancedui.UiHistory;
import java.util.List;
import java.util.function.UnaryOperator;

/** The unsaved style behind {@link PriceEditorScreen}, with Undo and the selected line. */
final class PriceEditorSession {

    private static final int MAX_UNDO_DEPTH = 100;

    private final UiHistory<PriceStyle> history;
    /** Null while the settings for all lines are shown. */
    private PriceLine selected;
    private boolean disabledHidden;

    PriceEditorSession(PriceStyle saved) {
        history = new UiHistory<>(saved, MAX_UNDO_DEPTH);
    }

    PriceStyle style() {
        return history.current();
    }

    PriceLine selected() {
        return selected;
    }

    void select(PriceLine line) {
        selected = line;
        history.endTyping();
    }

    boolean isDisabledHidden() {
        return disabledHidden;
    }

    /** Leaves disabled lines out of the list and the preview. */
    void setDisabledHidden(boolean disabledHidden) {
        this.disabledHidden = disabledHidden;
    }

    int disabledCount() {
        return (int) style().order().stream().filter(this::isDisabled).count();
    }

    private boolean isDisabled(PriceLine line) {
        return style().line(line).show() == Show.NEVER;
    }

    /** The lines in the list, in their order. The selected one always stays. */
    List<PriceLine> listedLines() {
        return style().order().stream()
                .filter(line -> !disabledHidden || line == selected || !isDisabled(line))
                .toList();
    }

    private PriceStyle withListedLineMoved(int from, int to) {
        List<PriceLine> lines = listedLines();
        return style().withLineAt(lines.get(from), style().order().indexOf(lines.get(to)));
    }

    /** Moves a line to another place in {@link #listedLines}. */
    void moveLine(int from, int to) {
        history.endLive(false); // The places are those from before the drag.
        history.push(withListedLineMoved(from, to));
    }

    /** Shows where a line would be while it is dragged. Nothing is left of it if {@code to} is {@code from}. */
    void previewMove(int from, int to) {
        history.endLive(false);
        if (from != to) {
            PriceStyle moved = withListedLineMoved(from, to);
            history.beginLive();
            history.replaceCurrent(moved);
        }
    }

    void edit(UnaryOperator<PriceStyle> change) {
        history.push(change.apply(style()));
    }

    /** All typing in one field until something else is done is one step. */
    void type(String field, UnaryOperator<PriceStyle> change) {
        history.pushTyping(field, change.apply(style()));
    }

    /** For a change that is shown while it goes on, such as in the color picker, which makes it one step. */
    void live(UnaryOperator<PriceStyle> change) {
        history.replaceCurrent(change.apply(style()));
    }

    UiHistory<PriceStyle> history() {
        return history;
    }
}
