package dev.blitical.aphrodite.event.lifecycle;

import dev.blitical.aphrodite.event.ViewerEvent;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Sent to a screen **just before it closes**, while its elements are still alive.
///
/// - Fires when the viewer closes the screen, opens another one, or logs out. [#reason()] tells which.
/// - **It can't stop the close.** Build your own "are you sure?" screen if you need one.
///
/// ```java
/// context.on(ScreenCloseEvent.class, close -> {
///     if (close.reason() == CloseReason.PLAYER) {
///         saveDraft(close.viewer());
///     }
///     return Propagation.PASS;
/// });
/// ```
public record ScreenCloseEvent(@NotNull Player viewer, @NotNull CloseReason reason) implements ViewerEvent {

    public ScreenCloseEvent {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(reason, "reason");
    }
}
