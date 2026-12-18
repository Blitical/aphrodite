package dev.blitical.aphrodite.event.lifecycle;

import dev.blitical.aphrodite.event.ViewerEvent;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Sent to a screen when **another screen is pushed over it**. It stays alive until the player comes back.
///
/// By default its signals keep running while it waits. A screen built with
/// [dev.blitical.aphrodite.inventory.flow.ScreenOptions#freezeWhilePaused()] holds its effects back instead.
public record ScreenPauseEvent(@NotNull Player viewer) implements ViewerEvent {

    public ScreenPauseEvent {
        Objects.requireNonNull(viewer, "viewer");
    }
}
