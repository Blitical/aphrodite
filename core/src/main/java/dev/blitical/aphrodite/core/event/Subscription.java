package dev.blitical.aphrodite.core.event;

import dev.blitical.aphrodite.event.Delivery;
import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.Propagation;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One handler in a [HandlerChain]. Keep it to unsubscribe with [HandlerChain#remove(Subscription)].
///
/// **Channels keep bridged events from arriving twice.** An event that came through a bridge channel only reaches
/// subscriptions holding that channel: a Bukkit event fires once per priority, and each priority is its own channel.
/// Events delivered directly, like clicks and published events, have no channel and reach every matching handler.
public final class Subscription<E> {

    private final @NotNull Class<E> type;
    private final @Nullable Object channel;
    private final @NotNull DeliveryHandler<? super E> handler;

    Subscription(@NotNull Class<E> type, @Nullable Object channel, @NotNull DeliveryHandler<? super E> handler) {
        this.type = Objects.requireNonNull(type, "type");
        this.channel = channel;
        this.handler = Objects.requireNonNull(handler, "handler");
    }

    boolean accepts(@NotNull Dispatch dispatch) {
        Object arrivedThrough = dispatch.channel();
        return (arrivedThrough == null || arrivedThrough == channel) && type.isInstance(dispatch.event());
    }

    @NotNull Propagation offer(@NotNull Dispatch dispatch, @NotNull Delivery delivery) {
        return Objects.requireNonNull(handler.handle(type.cast(dispatch.event()), delivery),
                "An event handler returned null");
    }
}
