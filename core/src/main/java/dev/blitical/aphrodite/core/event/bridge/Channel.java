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
/// - Leases and closing run under the hub's lock. Delivery runs on any thread.
abstract class Channel {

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

    /// Subscribes to the platform. Runs at most once.
    protected abstract @NotNull AutoCloseable bind() throws Exception;

    /// Counts a listener of `type`.
    protected void retained(@NotNull Class<?> type) {
    }

    /// Stops counting a listener of `type`.
    protected void released(@NotNull Class<?> type) {
    }

    final void retain(@NotNull Class<?> type) {
        leases++;
        retained(type);
        if (bindAttempted) {
            return;
        }
        bindAttempted = true;
        try {
            subscription = bind();
        } catch (Exception | LinkageError exception) {
            hub.log(Level.SEVERE, "Could not subscribe a bridge to " + describe(), exception);
        }
    }

    final void release(@NotNull Class<?> type) {
        if (closed) {
            return;
        }
        released(type);
        if (--leases == 0) {
            hub.scheduleIdleCheck(this, ++idleGeneration);
        }
    }

    final void closeIfIdle(int generation) {
        if (!closed && leases == 0 && generation == idleGeneration) {
            close();
            forget.accept(this);
        }
    }

    final void close() {
        if (closed) {
            return;
        }
        closed = true;
        AutoCloseable bound = subscription;
        subscription = null;
        if (bound == null) {
            return;
        }
        try {
            bound.close();
        } catch (Exception | LinkageError exception) {
            hub.log(Level.WARNING, "Could not unsubscribe a bridge from " + describe(), exception);
        }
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
}
