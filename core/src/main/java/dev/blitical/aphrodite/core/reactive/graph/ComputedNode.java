package dev.blitical.aphrodite.core.reactive.graph;

import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A cached computed value, worked out lazily on the owning thread.
///
/// **Throwing caches the exception** until a dependency changes, so readers see the same failure instead of
/// re-running broken code on every read.
public final class ComputedNode<T> extends ObserverNode implements SharedSource<T> {

    private final @NotNull Supplier<? extends T> computation;
    private final @NotNull BiPredicate<? super T, ? super T> equality;
    private @Nullable T value;
    private volatile @Nullable Published<T> shared;
    private @Nullable RuntimeException failure;
    private boolean running;

    public ComputedNode(@NotNull ReactiveDomain domain, @NotNull Supplier<? extends T> computation,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        super(domain);
        this.computation = Objects.requireNonNull(computation, "computation");
        this.equality = Objects.requireNonNull(equality, "equality");
    }

    @Override
    public @NotNull T get() {
        ObserverNode observer = Tracker.currentObserver();
        if (observer == null) {
            return peek();
        }
        if (observer.domain != domain) {
            return observer.domain.mirrorOf(this).readBy(observer);
        }

        try {
            refresh();
        } finally {
            // Tracked after refreshing so the recorded version includes this evaluation, and tracked even when the
            // refresh failed so the reader recovers once the failure's cause changes.
            observer.track(this);
        }
        return current(true);
    }

    @Override
    public @NotNull T peek() {
        if (!domain.isOwnerThread()) {
            Published<T> published = shared;
            if (published == null) {
                throw new IllegalStateException(
                        "This computed has not been evaluated in its own domain yet, so other threads cannot peek it");
            }
            return published.value();
        }
        refresh();
        return current(false);
    }

    @Override
    public @NotNull ReactiveDomain sourceDomain() {
        return domain;
    }

    @Override
    public @Nullable Published<T> published() {
        return shared;
    }

    @Override
    public int version() {
        return version;
    }

    @Override
    void refreshIfStale() {
        refresh();
    }

    @Override
    boolean isStale() {
        return state != CLEAN;
    }

    @Override
    void onStale() {
        for (int index = 0; index < observerCount; index++) {
            observers[index].mark(CHECK);
        }
    }

    @Override
    void run() {
        state = CLEAN;
        T next = null;
        RuntimeException error = null;
        Tracker tracker = Tracker.current();
        ObserverNode previous = startTracking(tracker);
        try {
            next = computation.get();
        } catch (RuntimeException exception) {
            error = exception;
        } finally {
            stopTracking(tracker, previous);
        }

        if (error == null && next == null) {
            error = new NullPointerException("A computed signal returned null");
        }
        if (error != null) {
            if (error != failure) {
                failure = error;
                notifyChanged();
            }
            return;
        }

        T old = value;
        if (failure == null && old != null && equality.test(old, next)) {
            return;
        }
        failure = null;
        value = next;
        notifyChanged();
        shared = new Published<>(next, version);
    }

    @Override
    protected void release() {
        if (!disposed) {
            disposed = true;
            unlinkSources();
        }
    }

    /// Recomputes the value.
    ///
    /// - The cycle guard covers the **whole** refresh, including the walk over sources.
    /// - So a cycle closed through a dependency that was fine last run is **reported**, instead of returning a stale
    ///   cached value or recursing forever.
    private void refresh() {
        if (running) {
            throw new IllegalStateException("Cycle detected: a computed signal depends on itself");
        }
        if (disposed || state == CLEAN) {
            return;
        }

        running = true;
        domain.enterRun();
        try {
            updateIfNecessary();
        } finally {
            running = false;
            domain.exitRun();
        }
    }

    private @NotNull T current(boolean tracked) {
        RuntimeException error = failure;
        if (error == PendingValue.INSTANCE && !tracked) {
            throw new IllegalStateException(
                    "This computed is still waiting for a value from another domain; read it inside an effect");
        }
        if (error != null) {
            throw error;
        }
        T current = value;
        if (current == null) {
            throw new IllegalStateException("This computed was disposed before it was ever evaluated");
        }
        return current;
    }

    /// Tells observers the value changed.
    ///
    /// - Only observers waiting in `CHECK` are upgraded.
    /// - A clean observer is the one running right now and reading this value, so it already sees the new result.
    private void notifyChanged() {
        version++;
        for (int index = 0; index < observerCount; index++) {
            ObserverNode observer = observers[index];
            if (observer.state == CHECK) {
                observer.state = DIRTY;
            }
        }
    }
}
