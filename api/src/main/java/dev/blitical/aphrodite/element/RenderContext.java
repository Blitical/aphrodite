package dev.blitical.aphrodite.element;

import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.ViewerEvent;
import dev.blitical.aphrodite.reactive.Scope;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// The [Scope] an [Element] renders in, plus **who it renders for** and **which events it hears**.
///
/// - Everything created here (signals, effects, timers, subscriptions) **stops when the element disappears**.
/// - It runs on the viewer's own thread.
public interface RenderContext extends Scope {

    /// The player this render is for. Each viewer of a screen gets its own render.
    @NotNull Player viewer();

    /// Calls `handler` for events of `type` aimed at this element, or sent to the whole screen.
    ///
    /// - [dev.blitical.aphrodite.event.TargetedEvent]s only arrive when they target this element's cell.
    /// - Other [ViewerEvent]s arrive whenever the viewer's screen receives one.
    /// - The subscription ends when this context closes. Subscribed inside an effect, it ends before that effect runs
    ///   again.
    /// - **Owning thread only.**
    ///
    /// @throws IllegalStateException if called from another thread
    <E extends ViewerEvent> void on(@NotNull Class<E> type, @NotNull EventHandler<? super E> handler);
}
