package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle.Show;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.ui.UiHistory;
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

    /** Moves a line to a place in {@link #listedLines}. */
    PriceStyle withListedLineAt(PriceLine line, int index) {
        return style().withLineAt(line, style().order().indexOf(listedLines().get(index)));
    }

    void edit(UnaryOperator<PriceStyle> change) {
        history.push(change.apply(style()));
    }

    /** All typing in one field until something else is done is one step. */
    void type(String field, UnaryOperator<PriceStyle> change) {
        history.pushTyping(field, change.apply(style()));
    }

    /** For a change that is shown while it goes on, such as dragging. All of it is one step. */
    void beginLive() {
        history.beginLive();
    }

    void live(UnaryOperator<PriceStyle> change) {
        history.replaceCurrent(change.apply(style()));
    }

    void endLive(boolean keep) {
        history.endLive(keep);
    }

    boolean canUndo() {
        return history.canUndo();
    }

    boolean canRedo() {
        return history.canRedo();
    }

    void undo() {
        history.undo();
    }

    void redo() {
        history.redo();
    }

    boolean isDirty() {
        return history.isDirty();
    }
}
