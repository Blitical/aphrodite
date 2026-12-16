package dev.blitical.aphrodite.core.reactive.owner;

import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// An ordered set of [Owned] items, disposed **newest first**.
public final class OwnedList {

    private @Nullable Owned head;
    private @Nullable Owned tail;

    public void add(@NotNull Owned item) {
        Objects.requireNonNull(item, "item");
        OwnedList previousOwner = item.owner;
        if (previousOwner != null) {
            previousOwner.unlink(item);
        }

        item.owner = this;
        item.previous = tail;
        Owned currentTail = tail;
        if (currentTail == null) {
            head = item;
        } else {
            currentTail.next = item;
        }
        tail = item;
    }

    /// Disposes every item, newest first.
    ///
    /// **One failure doesn't stop the others.** The first one is rethrown, with later ones attached as suppressed.
    public void disposeAll() {
        RuntimeException failure = null;
        for (Owned item = tail; item != null; item = tail) {
            unlink(item);
            try {
                item.release();
            } catch (RuntimeException exception) {
                if (failure == null) {
                    failure = exception;
                } else {
                    failure.addSuppressed(exception);
                }
            }
        }

        if (failure != null) {
            throw failure;
        }
    }

    void unlink(@NotNull Owned item) {
        Owned before = item.previous;
        Owned after = item.next;
        if (before == null) {
            head = after;
        } else {
            before.next = after;
        }
        if (after == null) {
            tail = before;
        } else {
            after.previous = before;
        }

        item.previous = null;
        item.next = null;
        item.owner = null;
    }
}
