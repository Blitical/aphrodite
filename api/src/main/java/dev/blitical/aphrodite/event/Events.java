package dev.blitical.aphrodite.event;

import org.jetbrains.annotations.NotNull;

/// Feeds **your own events** into Aphrodite screens, for example events built from packets.
///
/// Get it with `AphroditeProvider.get().events()`.
public interface Events {

    /// Delivers `event` to the screen its viewer has open.
    ///
    /// - **Any thread.** Delivery always happens on the viewer's own thread.
    /// - A [TargetedEvent] is routed to its target exactly like a click.
    /// - Any other [ViewerEvent] goes to every matching subscriber in the screen.
    /// - If the viewer has no Aphrodite screen open, the event is ignored.
    void publish(@NotNull ViewerEvent event);
}
