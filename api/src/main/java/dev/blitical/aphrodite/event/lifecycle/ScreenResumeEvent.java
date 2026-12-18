package dev.blitical.aphrodite.event.lifecycle;

import dev.blitical.aphrodite.event.ViewerEvent;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Sent to a paused screen when **the player comes back to it**, like with `back()`.
public record ScreenResumeEvent(@NotNull Player viewer) implements ViewerEvent {

    public ScreenResumeEvent {
        Objects.requireNonNull(viewer, "viewer");
    }
}
