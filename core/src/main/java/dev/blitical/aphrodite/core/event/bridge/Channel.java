package dev.blitical.aphrodite.core.event.bridge;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One live subscription to a bridged platform, **shared by every screen listener it serves**.
///
/// - The platform is subscribed with the first lease, and let go a while after the last one ends.
/// - A failed subscription is logged once. The channel stays, delivering nothing, until it goes idle.
/// - Leases and closing are counted under the hub's lock, but **the platform is only ever called outside it**: a
///   platform waiting for one of its own events while unsubscribing must never wait on a resolver stuck on the lock.
abstract class Channel {

    static final @NotNull Runnable NOTHING = () -> {
    };

    private final @NotNull EventHub hub;
    private final @NotNull Consumer<Channel> forget;
    private @Nullable AutoCloseable subscription;
    private boolean bindAttempted;
    private int leases;
    private int idleGeneration;
    private volatile boolean closed;

    Channel(@NotNull EventHub hub, @NotNull Consumer<Channel> forget) {
        this.hub = Objects.requireNonNull(hub, "hub");
        this.forget = Objects.requireNonNull(forget, "forget");
    }

    /// Subscribes to the platform. Runs at most once, outside the hub's lock.
    protected abstract @NotNull AutoCloseable bind() throws Exception;

    /// Counts a listener of `type`.
    protected void retained(@NotNull Class<?> type) {
    }

    /// Stops counting a listener of `type`.
    protected void released(@NotNull Class<?> type) {
    }

    /// Under the hub's lock.
    ///
    /// @return whether the caller must now call [#subscribe()], outside the lock
    final boolean retain(@NotNull Class<?> type) {
        leases++;
        retained(type);
        if (bindAttempted) {
            return false;
        }
        bindAttempted = true;
        return true;
    }

    /// Subscribes to the platform. **Outside the hub's lock.** A channel closed meanwhile lets go right away.
    final void subscribe() {
        AutoCloseable bound;
        try {
            bound = bind();
        } catch (Exception | LinkageError exception) {
            hub.log(Level.SEVERE, "Could not subscribe a bridge to " + describe(), exception);
            return;
        }

        boolean kept;
        synchronized (hub.lock()) {
            kept = !closed;
            if (kept) {
                subscription = bound;
            }
        }
        if (!kept) {
            unsubscribe(bound);
        }
    }

    /// Under the hub's lock.
    ///
    /// @return what to run once the lock is released
    final @NotNull Runnable release(@NotNull Class<?> type) {
        if (closed) {
            return NOTHING;
        }
        released(type);
        if (--leases != 0) {
            return NOTHING;
        }
        int generation = ++idleGeneration;
        return hub.scheduleIdleCheck(this, generation) ? NOTHING : closeIfIdle(generation);
    }

    /// Under the hub's lock.
    ///
    /// @return what to run once the lock is released
    final @NotNull Runnable closeIfIdle(int generation) {
        if (closed || leases != 0 || generation != idleGeneration) {
            return NOTHING;
        }
        forget.accept(this);
        return detach();
    }

    /// Marks the channel closed. Under the hub's lock.
    ///
    /// @return what unsubscribes the platform, to run once the lock is released
    final @NotNull Runnable detach() {
        if (closed) {
            return NOTHING;
        }
        closed = true;
        AutoCloseable bound = subscription;
        subscription = null;
        return bound == null ? NOTHING : () -> unsubscribe(bound);
    }

    final boolean isClosed() {
        return closed;
    }

    /// Hands a platform event to the screens, logging failures.
    final void deliver(@NotNull Object event) {
        if (!closed) {
            hub.deliverBridged(event, this);
        }
    }

    /// What the channel listens to, for logs.
    protected abstract @NotNull String describe();

    private void unsubscribe(@NotNull AutoCloseable bound) {
        try {
            bound.close();
        } catch (Exception | LinkageError exception) {
            hub.log(Level.WARNING, "Could not unsubscribe a bridge from " + describe(), exception);
        }
    }
}
