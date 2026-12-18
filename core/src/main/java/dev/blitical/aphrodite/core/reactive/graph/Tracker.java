package dev.blitical.aphrodite.core.reactive.graph;

import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Holds the observer **currently running on this thread**.
///
/// - **Per thread**, because Folia runs regions in parallel.
/// - Uses a `ThreadLocal` holding a mutable frame instead of `ScopedValue`: rebinding a scoped value allocates on every
///   run, while swapping a field allocates nothing.
public final class Tracker {

    private static final @NotNull ThreadLocal<Tracker> CURRENT = ThreadLocal.withInitial(Tracker::new);

    private @Nullable ObserverNode observer;

    private Tracker() {
    }

    public static @Nullable ObserverNode currentObserver() {
        return CURRENT.get().observer;
    }

    /// Runs `action` **without subscribing** whatever is running right now to the signals it reads.
    ///
    /// Scopes created inside `action` belong to their parent scope, never to the running effect's current run.
    public static <T> T untracked(@NotNull Supplier<T> action) {
        Tracker tracker = CURRENT.get();
        ObserverNode previous = tracker.swap(null);
        try {
            return action.get();
        } finally {
            tracker.swap(previous);
        }
    }

    /// Like [#untracked(Supplier)], for code that returns nothing.
    public static void runUntracked(@NotNull Runnable action) {
        Tracker tracker = CURRENT.get();
        ObserverNode previous = tracker.swap(null);
        try {
            action.run();
        } finally {
            tracker.swap(previous);
        }
    }

    static @NotNull Tracker current() {
        return CURRENT.get();
    }

    @Nullable ObserverNode swap(@Nullable ObserverNode next) {
        ObserverNode previous = observer;
        observer = next;
        return previous;
    }
}
