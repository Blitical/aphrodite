package dev.blitical.aphrodite.element;

import dev.blitical.aphrodite.event.Delivery;
import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// The [Scope] an [Element] renders in, plus **who it renders for** and **which events it hears**.
///
/// - Everything created here (signals, effects, timers, subscriptions) **stops when the element disappears**.
/// - It runs on the viewer's own thread.
public interface RenderContext extends Scope {

    /// The player this render is for. Each viewer of a screen gets its own render.
    @NotNull Player viewer();

    /// A context for a **part of this render that can end early**, like a step that waits for one click.
    ///
    /// - Its state lives in a child scope, so closing it closes everything created in it.
    /// - Its event handlers listen here, and **go quiet once it closes**.
    /// - Close it when the part is done. It also closes with this context.
    default @NotNull RenderContext branch() {
        return new BranchContext(this, child());
    }

    /// Calls `handler` for events of `type` aimed at this element, or sent to the whole screen.
    ///
    /// - **`type` can be any event class**: your own [dev.blitical.aphrodite.event.ViewerEvent]s, Bukkit events, or
    ///   events of a platform someone [bridged](dev.blitical.aphrodite.event.Events#bridge).
    /// - A resolver decides whose screen an event is for, and whether it is aimed at one cell or the whole screen.
    ///   Events aimed at a cell only arrive when they hit this element's cell.
    /// - Bridged events are only subscribed to while someone listens, so listening costs nothing elsewhere.
    /// - The subscription ends when this context closes. Subscribed inside an effect, it ends before that effect runs
    ///   again.
    /// - **Owning thread only.**
    ///
    /// @throws IllegalStateException if called from another thread, or if several bridges handle `type`
    default <E> void on(@NotNull Class<E> type, @NotNull EventHandler<? super E> handler) {
        Objects.requireNonNull(handler, "handler");
        on(type, ListenOptions.DEFAULT, (event, delivery) -> handler.handle(event));
    }

    /// Like [#on(Class, EventHandler)], and tells `handler` [how the event arrived](Delivery): its cell, whether it
    /// came late, and the live inventory slot it reached.
    ///
    /// @throws IllegalStateException if called from another thread, or if several bridges handle `type`
    default <E> void on(@NotNull Class<E> type, @NotNull DeliveryHandler<? super E> handler) {
        on(type, ListenOptions.DEFAULT, handler);
    }

    /// Like [#on(Class, EventHandler)], with [ListenOptions] for bridged events, like a Bukkit priority.
    ///
    /// @throws IllegalStateException if called from another thread, or if several bridges handle `type`
    default <E> void on(@NotNull Class<E> type, @NotNull ListenOptions options,
            @NotNull EventHandler<? super E> handler) {
        Objects.requireNonNull(handler, "handler");
        on(type, options, (event, delivery) -> handler.handle(event));
    }

    /// Like [#on(Class, DeliveryHandler)], with [ListenOptions] for bridged events, like a Bukkit priority.
    ///
    /// @throws IllegalStateException if called from another thread, or if several bridges handle `type`
    <E> void on(@NotNull Class<E> type, @NotNull ListenOptions options, @NotNull DeliveryHandler<? super E> handler);
}
