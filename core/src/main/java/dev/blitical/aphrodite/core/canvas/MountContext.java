package dev.blitical.aphrodite.core.canvas;

import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.event.HandlerChain;
import dev.blitical.aphrodite.core.event.Subscription;
import dev.blitical.aphrodite.core.reactive.ForwardingScope;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// The [RenderContext] of one mounted element, page or canvas.
///
/// - A subscription goes into this context's own chain, which targeted routing walks, and **also** into the session's
///   broadcast chain, for events sent to the whole screen. Even targeted event types can arrive that way, when a
///   resolver sends them to the whole screen.
/// - It holds a lease on the bridge channel for its type while it lasts, so bridges subscribe only to what is used.
/// - **Whole-screen events skip it while its layer is hidden**, like a tab kept alive in the background.
public class MountContext extends ForwardingScope implements RenderContext {

    private final @NotNull MountEnvironment<?> environment;
    private final @NotNull HandlerChain handlers;
    private final @NotNull LayerActivity activity;

    public MountContext(@NotNull Scope scope, @NotNull MountEnvironment<?> environment,
            @NotNull HandlerChain handlers, @NotNull LayerActivity activity) {
        super(scope);
        this.environment = Objects.requireNonNull(environment, "environment");
        this.handlers = Objects.requireNonNull(handlers, "handlers");
        this.activity = Objects.requireNonNull(activity, "activity");
    }

    @Override
    public final @NotNull Player viewer() {
        return environment.viewer();
    }

    @Override
    public final <E> void on(@NotNull Class<E> type, @NotNull ListenOptions options,
            @NotNull DeliveryHandler<? super E> handler) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(handler, "handler");
        requireOwnerThread();

        EventInterest.Lease lease = environment.interest().listen(type, options);
        try {
            Object channel = lease.channel();
            HandlerChain broadcast = environment.broadcast();
            Subscription<E> local = handlers.add(type, channel, handler);
            Subscription<E> shared = broadcast.add(type, channel, (event, delivery) -> activity.isActive()
                    ? handler.handle(event, delivery)
                    : Propagation.PASS);
            onCleanup(() -> {
                unsubscribe(local, shared);
                lease.release();
            });
        } catch (RuntimeException exception) {
            lease.release();
            throw exception;
        }
    }

    /// A branch with **its own subscriptions**, which end when it closes instead of lingering until this one does.
    @Override
    public @NotNull RenderContext branch() {
        return new MountContext(child(), environment, handlers, activity);
    }

    public final @NotNull LayerActivity activity() {
        return activity;
    }

    public final @NotNull HandlerChain handlers() {
        return handlers;
    }

    protected final void requireOwnerThread() {
        if (!domain().isOwnerThread()) {
            throw new IllegalStateException("Render contexts can only be used on the viewer's own thread");
        }
    }

    private void unsubscribe(@NotNull Subscription<?> local, @NotNull Subscription<?> shared) {
        handlers.remove(local);
        environment.broadcast().remove(shared);
    }
}
