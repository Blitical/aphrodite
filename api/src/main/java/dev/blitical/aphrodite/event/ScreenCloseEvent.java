package dev.blitical.aphrodite.event;

import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Sent to a screen **just before it closes**, while its elements are still alive.
///
/// - Fires when the viewer closes the screen, opens another one, or logs out.
/// - **It can't stop the close.** Build your own "are you sure?" screen if you need one.
///
/// ```java
/// context.on(ScreenCloseEvent.class, close -> {
///     saveDraft(close.viewer());
///     return Propagation.PASS;
/// });
/// ```
public record ScreenCloseEvent(@NotNull Player viewer) implements ViewerEvent {

    public ScreenCloseEvent {
        Objects.requireNonNull(viewer, "viewer");
    }
}
