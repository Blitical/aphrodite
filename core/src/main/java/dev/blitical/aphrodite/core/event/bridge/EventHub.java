package dev.blitical.aphrodite.core.event.bridge;

import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.event.ScreenRouter;
import dev.blitical.aphrodite.event.Events;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.event.bridge.EventBridge;
import dev.blitical.aphrodite.event.bridge.EventResolver;
import dev.blitical.aphrodite.event.bridge.Registration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Where every event enters Aphrodite: **resolvers, bridges, and the channels screens listen through**.
///
/// - Each listener takes a lease on the channel of the bridge covering its event class. The bridge subscribes to
///   its platform with the first lease, and lets go [#IDLE_TICKS] after the last one ends, so screens that rebuild
///   don't churn platform listeners.
/// - Bridged events reach only listeners of their own channel, so an event never arrives twice. Published events
///   reach every listener of their class.
/// - Bukkit events are bridged from the start.
public final class EventHub implements Events, EventInterest, AutoCloseable {

    /// How long a channel nobody listens to stays subscribed.
    static final long IDLE_TICKS = 100;

    private final @NotNull Plugin host;
    private final @NotNull ResolverTable resolvers = new ResolverTable();
    private final @NotNull Object lock = new Object();
    private final @NotNull List<Declaration> declarations = new ArrayList<>();
    private volatile @Nullable ScreenRouter router;
    private boolean closed;

    public EventHub(@NotNull Plugin host) {
        this.host = Objects.requireNonNull(host, "host");
        declarations.addAll(declare(BukkitBridge.INSTANCE));
    }

    /// Sets where resolved events go. Until then, events go nowhere.
    public void routeTo(@NotNull ScreenRouter screens) {
        this.router = Objects.requireNonNull(screens, "screens");
    }

    @Override
    public void publish(@NotNull Object event) {
        deliver(Objects.requireNonNull(event, "event"), null);
    }

    @Override
    public <E> @NotNull Registration resolve(@NotNull Class<E> type, @NotNull EventResolver<? super E> resolver) {
        return resolvers.add(type, resolver);
    }

    @Override
    public @NotNull Registration bridge(@NotNull EventBridge bridge) {
        List<Declaration> declared = declare(Objects.requireNonNull(bridge, "bridge"));
        synchronized (lock) {
            if (closed) {
                throw new IllegalStateException("Aphrodite is shutting down and no longer takes bridges");
            }
            for (Declaration declaration : declared) {
                for (Declaration other : declarations) {
                    if (other.baseType() == declaration.baseType()) {
                        throw new IllegalArgumentException(declaration.baseType().getName()
                                + " is bridged already");
                    }
                }
            }
            declarations.addAll(declared);
        }

        AtomicBoolean removed = new AtomicBoolean();
        return () -> {
            if (!removed.compareAndSet(false, true)) {
                return;
            }
            List<Runnable> unsubscribes = new ArrayList<>();
            synchronized (lock) {
                declarations.removeAll(declared);
                declared.forEach(declaration -> unsubscribes.addAll(declaration.closeAll()));
            }
            unsubscribes.forEach(Runnable::run);
        };
    }

    /// @throws IllegalStateException if several bridges cover `type` and none is more specific
    @Override
    public @NotNull Lease listen(@NotNull Class<?> type, @NotNull ListenOptions options) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(options, "options");
        Channel channel;
        boolean subscribe;
        synchronized (lock) {
            Declaration declaration = closed ? null : covering(type);
            if (declaration == null) {
                return Lease.DIRECT;
            }
            channel = declaration.channel(this, type, options);
            subscribe = channel.retain(type);
        }
        if (subscribe) {
            channel.subscribe();
        }
        return new ChannelLease(channel, type);
    }

    /// Closes every channel. Listeners from then on only get published events.
    @Override
    public void close() {
        List<Runnable> unsubscribes = new ArrayList<>();
        synchronized (lock) {
            closed = true;
            declarations.forEach(declaration -> unsubscribes.addAll(declaration.closeAll()));
            declarations.clear();
        }
        unsubscribes.forEach(Runnable::run);
    }

    void deliverBridged(@NotNull Object event, @NotNull Channel channel) {
        try {
            deliver(event, channel);
        } catch (RuntimeException | LinkageError exception) {
            log(Level.SEVERE, "Could not deliver " + event.getClass().getName() + " to screens", exception);
        }
    }

    @NotNull Object lock() {
        return lock;
    }

    /// Under the lock.
    ///
    /// @return false if nothing runs later anymore, so the channel should close now
    boolean scheduleIdleCheck(@NotNull Channel channel, int generation) {
        if (!host.isEnabled()) {
            return false;
        }
        try {
            host.getServer().getGlobalRegionScheduler().runDelayed(host, task -> {
                Runnable unsubscribe;
                synchronized (lock) {
                    unsubscribe = channel.closeIfIdle(generation);
                }
                unsubscribe.run();
            }, IDLE_TICKS);
            return true;
        } catch (IllegalPluginAccessException disabledMeanwhile) {
            return false;
        }
    }

    void log(@NotNull Level level, @NotNull String message, @NotNull Throwable exception) {
        host.getLogger().log(level, message, exception);
    }

    private void deliver(@NotNull Object event, @Nullable Object channel) {
        ScreenRouter screens = router;
        if (screens != null) {
            resolvers.resolve(event, new RoutingSink(screens, event, channel));
        }
    }

    private @NotNull List<Declaration> declare(@NotNull EventBridge bridge) {
        Binder binder = new Binder(host);
        try {
            bridge.bind(binder);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("The bridge failed to declare its events", exception);
        }
        return binder.finish();
    }

    private @Nullable Declaration covering(@NotNull Class<?> type) {
        Declaration best = null;
        for (Declaration declaration : declarations) {
            Class<?> base = declaration.baseType();
            if (base.isAssignableFrom(type) && (best == null || best.baseType().isAssignableFrom(base))) {
                best = declaration;
            }
        }
        if (best == null) {
            return null;
        }

        for (Declaration declaration : declarations) {
            Class<?> base = declaration.baseType();
            if (base.isAssignableFrom(type) && !base.isAssignableFrom(best.baseType())) {
                throw new IllegalStateException("Several bridges cover " + type.getName() + ", and none of their "
                        + "base types is more specific than the others");
            }
        }
        return best;
    }

    private final class ChannelLease implements Lease {

        private final @NotNull Channel channel;
        private final @NotNull Class<?> type;
        private final @NotNull AtomicBoolean released = new AtomicBoolean();

        private ChannelLease(@NotNull Channel channel, @NotNull Class<?> type) {
            this.channel = Objects.requireNonNull(channel, "channel");
            this.type = Objects.requireNonNull(type, "type");
        }

        @Override
        public @NotNull Object channel() {
            return channel;
        }

        @Override
        public void release() {
            if (!released.compareAndSet(false, true)) {
                return;
            }
            Runnable unsubscribe;
            synchronized (lock) {
                unsubscribe = channel.release(type);
            }
            unsubscribe.run();
        }
    }

    private record RoutingSink(@NotNull ScreenRouter screens, @NotNull Object event, @Nullable Object channel)
            implements EventResolver.Sink {

        @Override
        public void screen(@NotNull Player viewer) {
            screens.route(Objects.requireNonNull(viewer, "viewer"), event, null, channel);
        }

        @Override
        public void target(@NotNull Player viewer, @NotNull Target target) {
            screens.route(Objects.requireNonNull(viewer, "viewer"), event, Objects.requireNonNull(target, "target"),
                    channel);
        }
    }
}
