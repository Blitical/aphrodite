package dev.blitical.aphrodite.event.lifecycle;

import dev.blitical.aphrodite.event.ViewerEvent;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Sent to a screen that **can't be closed right now** when the player tried to close it. The screen opens again.
///
/// Use it to tell the player why, like with an action bar message.
///
/// @param reason how the screen was being closed, usually [CloseReason#PLAYER]
public record ScreenCloseBlockedEvent(@NotNull Player viewer, @NotNull CloseReason reason) implements ViewerEvent {

    public ScreenCloseBlockedEvent {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(reason, "reason");
    }
}
