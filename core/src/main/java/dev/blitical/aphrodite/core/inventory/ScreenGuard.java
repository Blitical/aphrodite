package dev.blitical.aphrodite.core.inventory;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/// Tracks open screens **until their inventory is really gone**, so a shutdown never leaves one unguarded.
///
/// - A screen counts as gone once it is [released](#release(Object)): its inventory closed, or its viewer was
///   removed. Its scope ending is not enough while shutting down, because shutdown closes every scope.
/// - After [#shutdown(Consumer, BiConsumer, Runnable)], every screen still tracked is **denied** all interaction.
/// - The "all released" callback runs once, when the last screen is released, so the inventory listener can stay
///   registered until then.
/// - **Any thread.** Admitting a screen and starting the shutdown are atomic, so no screen slips in after the
///   shutdown took its snapshot.
public final class ScreenGuard<S> {

    private final @NotNull Set<S> guarded = ConcurrentHashMap.newKeySet();
    private final @NotNull AtomicBoolean shuttingDown = new AtomicBoolean();
    private final @NotNull AtomicReference<Runnable> whenAllReleased = new AtomicReference<>();

    /// Starts guarding `screen`.
    ///
    /// @throws IllegalStateException if the guard is shutting down
    public void track(@NotNull S screen) {
        Objects.requireNonNull(screen, "screen");
        synchronized (guarded) {
            if (shuttingDown.get()) {
                throw new IllegalStateException("Aphrodite is shutting down and no longer opens screens");
            }
            guarded.add(screen);
        }
    }

    /// Stops guarding `screen`, because its inventory closed or its viewer is gone.
    public void release(@NotNull S screen) {
        guarded.remove(screen);
        runIfAllReleased();
    }

    /// Called when `screen`'s scope ended. Releases it, **unless shutting down**.
    ///
    /// @return whether `screen` was released
    public boolean scopeEnded(@NotNull S screen) {
        if (shuttingDown.get()) {
            return false;
        }
        release(screen);
        return true;
    }

    /// Whether interaction with `screen` must be refused outright: it is still open while shutting down.
    public boolean denies(@NotNull S screen) {
        return shuttingDown.get() && guarded.contains(screen);
    }

    public boolean isShuttingDown() {
        return shuttingDown.get();
    }

    /// Asks every guarded screen to close and **keeps guarding the ones that don't close yet**.
    ///
    /// - `closer` may close a screen right away, later, or not at all. Each screen stays guarded until it is
    ///   released.
    /// - A `closer` that throws is reported to `failed`, and that screen stays guarded.
    /// - `allReleased` runs once, as soon as nothing is guarded, possibly before this method returns.
    /// - Calling it again does nothing.
    public void shutdown(@NotNull Consumer<? super S> closer, @NotNull BiConsumer<? super S, RuntimeException> failed,
            @NotNull Runnable allReleased) {
        Objects.requireNonNull(closer, "closer");
        Objects.requireNonNull(failed, "failed");
        Objects.requireNonNull(allReleased, "allReleased");
        List<S> open;
        synchronized (guarded) {
            if (!shuttingDown.compareAndSet(false, true)) {
                return;
            }
            whenAllReleased.set(allReleased);
            open = List.copyOf(guarded);
        }

        for (S screen : open) {
            try {
                closer.accept(screen);
            } catch (RuntimeException exception) {
                failed.accept(screen, exception);
            }
        }
        runIfAllReleased();
    }

    private void runIfAllReleased() {
        if (!shuttingDown.get() || !guarded.isEmpty()) {
            return;
        }
        Runnable callback = whenAllReleased.getAndSet(null);
        if (callback != null) {
            callback.run();
        }
    }
}
