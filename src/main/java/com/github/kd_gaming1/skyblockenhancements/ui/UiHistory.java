package com.github.kd_gaming1.skyblockenhancements.ui;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/** Bounded Undo/Redo snapshot stack for editor state. */
public final class UiHistory<T> {

    private final T initial;
    private final int maxDepth;
    private final Deque<T> undoStack = new ArrayDeque<>();
    private final Deque<T> redoStack = new ArrayDeque<>();
    private T current;
    private T dirtyCheckedState;
    private boolean cachedDirty;

    public UiHistory(T initial, int maxDepth) {
        this.initial = Objects.requireNonNull(initial, "initial");
        this.current = initial;
        this.dirtyCheckedState = initial;
        this.cachedDirty = false;
        this.maxDepth = Math.max(1, maxDepth);
    }

    public T current() {
        return current;
    }

    public boolean isDirty() {
        if (current == initial) {
            return false;
        }
        if (current != dirtyCheckedState) {
            dirtyCheckedState = current;
            cachedDirty = !Objects.equals(initial, current);
        }
        return cachedDirty;
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public void push(T next) {
        Objects.requireNonNull(next, "next");
        if (Objects.equals(current, next)) {
            return;
        }
        undoStack.push(current);
        while (undoStack.size() > maxDepth) {
            undoStack.removeLast();
        }
        current = next;
        redoStack.clear();
    }

    /** Updates the current snapshot in place (for live drag/typing previews before commit). */
    public void replaceCurrent(T state) {
        this.current = Objects.requireNonNull(state, "state");
    }

    public T undo() {
        if (undoStack.isEmpty()) {
            return current;
        }
        redoStack.push(current);
        current = undoStack.pop();
        return current;
    }

    public T redo() {
        if (redoStack.isEmpty()) {
            return current;
        }
        undoStack.push(current);
        current = redoStack.pop();
        return current;
    }
}
