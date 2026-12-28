package com.github.kd_gaming1.skyblockenhancements.ui;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * Bounded Undo/Redo snapshot stack for editor state. Typing in one field is a single step, and so is a live change
 * such as a drag.
 */
public final class UiHistory<T> {

    private final T initial;
    private final int maxDepth;
    private final Deque<T> undoStack = new ArrayDeque<>();
    private final Deque<T> redoStack = new ArrayDeque<>();
    private T current;
    private T dirtyCheckedState;
    private boolean cachedDirty;
    /** What the last {@link #pushTyping} was for, or null after anything else. */
    private String typingTag;
    private T beforeLive;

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
        endTyping();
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

    /** Pushes with the same {@code tag} in a row share one undo step. A null tag always starts a new one. */
    public void pushTyping(String tag, T next) {
        if (Objects.equals(current, next)) {
            return; // Must not claim the tag: the next real edit still needs its own undo step.
        }
        if (tag != null && tag.equals(typingTag)) {
            replaceCurrent(next);
        } else {
            push(next);
            typingTag = tag;
        }
    }

    /** Makes the next {@link #pushTyping} start a new undo step. */
    public void endTyping() {
        typingTag = null;
    }

    /** Starts a change that is shown with {@link #replaceCurrent} while it goes on. */
    public void beginLive() {
        endTyping();
        beforeLive = current;
    }

    /** The state before the live change that is going on, or null. */
    public T beforeLive() {
        return beforeLive;
    }

    /** Records everything since {@link #beginLive} as one undo step, or takes it back. */
    public void endLive(boolean keep) {
        if (beforeLive == null) {
            return;
        }
        T changed = current;
        current = beforeLive;
        beforeLive = null;
        if (keep) {
            push(changed);
        }
    }

    /** Updates the current snapshot in place (for live drag/typing previews before commit). */
    public void replaceCurrent(T state) {
        this.current = Objects.requireNonNull(state, "state");
    }

    public T undo() {
        endTyping();
        if (undoStack.isEmpty()) {
            return current;
        }
        redoStack.push(current);
        current = undoStack.pop();
        return current;
    }

    public T redo() {
        endTyping();
        if (redoStack.isEmpty()) {
            return current;
        }
        undoStack.push(current);
        current = redoStack.pop();
        return current;
    }
}
