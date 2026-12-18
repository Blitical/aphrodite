package dev.blitical.aphrodite.core.event;

import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.Propagation;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// One handler in a [HandlerChain]. Keep it to unsubscribe with [HandlerChain#remove(Subscription)].
public final class Subscription<E> {

    private final @NotNull Class<E> type;
    private final @NotNull EventHandler<? super E> handler;

    Subscription(@NotNull Class<E> type, @NotNull EventHandler<? super E> handler) {
        this.type = Objects.requireNonNull(type, "type");
        this.handler = Objects.requireNonNull(handler, "handler");
    }

    @NotNull Propagation offer(@NotNull Object event) {
        if (!type.isInstance(event)) {
            return Propagation.PASS;
        }
        return Objects.requireNonNull(handler.handle(type.cast(event)), "An event handler returned null");
    }
}
