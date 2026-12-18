package dev.blitical.aphrodite.event;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// An event for **one viewer's open screen**.
///
/// - Implement it for your own events, then hand them to [Events#publish(ViewerEvent)].
/// - Every handler subscribed with [dev.blitical.aphrodite.element.RenderContext#on(Class, EventHandler)] in that
///   viewer's screen sees it, in subscription order, until one consumes it.
/// - Need it to reach **one element**? Implement [TargetedEvent] instead.
public interface ViewerEvent {

    @NotNull Player viewer();
}
