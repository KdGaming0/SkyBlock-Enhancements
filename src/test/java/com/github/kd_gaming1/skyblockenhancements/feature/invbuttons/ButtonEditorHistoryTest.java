package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonEditorSession.History;
import org.junit.jupiter.api.Test;

class ButtonEditorHistoryTest {

    @Test
    void undoAndRedoTraverseSnapshotsAndClearRedoOnNewEdit() {
        History<String> history = new History<>("v0", 50);
        assertFalse(history.canUndo());
        assertFalse(history.canRedo());
        assertFalse(history.isDirty());

        history.push("v1");
        history.push("v2");
        assertTrue(history.canUndo());
        assertFalse(history.canRedo());
        assertTrue(history.isDirty());
        assertEquals("v2", history.current());

        assertEquals("v1", history.undo());
        assertTrue(history.canRedo());
        assertEquals("v0", history.undo());
        assertFalse(history.canUndo());
        assertFalse(history.isDirty());

        assertEquals("v1", history.redo());
        assertTrue(history.isDirty());

        // Branching clears redo history
        history.push("v1b");
        assertFalse(history.canRedo());
        assertEquals("v1b", history.current());
        assertEquals("v1", history.undo());
    }

    @Test
    void skipsNoOpPushesAndRespectsMaxDepth() {
        History<Integer> history = new History<>(0, 3);
        history.push(0);
        assertFalse(history.canUndo());

        history.push(1);
        history.push(2);
        history.push(3);
        history.push(4);

        // Max depth 3 keeps [3, 2, 1] on the undo stack (0 was evicted)
        assertEquals(3, history.undo());
        assertEquals(2, history.undo());
        assertEquals(1, history.undo());
        assertFalse(history.canUndo());
        assertEquals(1, history.undo());
    }

    @Test
    void replaceCurrentSupportsLiveDragPreviewAndSingleUndoCommit() {
        History<String> history = new History<>("start", 10);
        String beforeDrag = history.current();

        history.replaceCurrent("drag-1");
        history.replaceCurrent("drag-2");
        history.replaceCurrent("drag-end");
        assertFalse(history.canUndo());

        String finalState = history.current();
        history.replaceCurrent(beforeDrag);
        history.push(finalState);

        assertTrue(history.canUndo());
        assertEquals("drag-end", history.current());
        assertEquals("start", history.undo());
        assertEquals("drag-end", history.redo());
    }

    @Test
    void isDirtyTracksEqualDistinctInstancesAcrossReplaceUndoAndRedo() {
        String initial = new String("initial");
        History<String> history = new History<>(initial, 10);
        assertFalse(history.isDirty());

        history.replaceCurrent(new String("initial"));
        assertFalse(history.isDirty());

        history.replaceCurrent("changed");
        assertTrue(history.isDirty());

        history.replaceCurrent(new String("initial"));
        assertFalse(history.isDirty());

        history.push("v1");
        assertTrue(history.isDirty());
        history.undo();
        assertFalse(history.isDirty());
        history.redo();
        assertTrue(history.isDirty());
    }
}
