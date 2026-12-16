package dev.blitical.aphrodite.core.reactive.graph;

import dev.blitical.aphrodite.core.reactive.owner.Owned;
import java.util.Arrays;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.VisibleForTesting;

/// A node other nodes can depend on.
///
/// Its observer list is **only touched on its domain's owning thread**.
public abstract class ReactiveNode extends Owned {

    private static final ObserverNode @NotNull [] NO_OBSERVERS = new ObserverNode[0];

    final @NotNull ReactiveDomain domain;
    ObserverNode @NotNull [] observers = NO_OBSERVERS;
    int observerCount;

    /// Observers that read this node in a run that hasn't committed yet.
    ///
    /// - A node counts as unobserved only when **both** this and the committed count are zero.
    /// - So a nested run dropping its read can't release a node an outer run still holds.
    int provisionalReaders;

    /// Goes up whenever the value changes.
    ///
    /// Lets an observer spot a change that happened between reading this node and subscribing to it at the end of its
    /// run.
    int version;

    ReactiveNode(@NotNull ReactiveDomain domain) {
        this.domain = Objects.requireNonNull(domain, "domain");
    }

    @VisibleForTesting
    public final int observerCount() {
        return observerCount;
    }

    final void addObserver(@NotNull ObserverNode observer) {
        if (observerCount == observers.length) {
            observers = Arrays.copyOf(observers, Math.max(4, observerCount * 2));
        }
        observers[observerCount++] = observer;
        if (observerCount == 1) {
            onObserved();
        }
    }

    final void removeObserver(@NotNull ObserverNode observer) {
        for (int index = observerCount - 1; index >= 0; index--) {
            if (observers[index] == observer) {
                int last = --observerCount;
                observers[index] = observers[last];
                observers[last] = null;
                if (last == 0 && provisionalReaders == 0) {
                    onUnobserved();
                }
                return;
            }
        }
    }

    /// Brings this node up to date if it might be stale. Signals are always current.
    void refreshIfStale() {
    }

    boolean isStale() {
        return false;
    }

    void onObserved() {
    }

    void onUnobserved() {
    }
}
