package dev.blitical.aphrodite.core.canvas;

import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.event.HandlerChain;
import dev.blitical.aphrodite.core.layout.Transparency;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// What every element mounted in one screen session shares.
///
/// @param viewer the player the session renders for
/// @param transparency how to recognise a cell that passes
/// @param broadcast every subscription to untargeted events in the session, in subscription order
/// @param interest where subscriptions tell bridges which events are listened to
public record MountEnvironment<C>(@NotNull Player viewer, @NotNull Transparency<C> transparency,
        @NotNull HandlerChain broadcast, @NotNull EventInterest interest) {

    public MountEnvironment {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(transparency, "transparency");
        Objects.requireNonNull(broadcast, "broadcast");
        Objects.requireNonNull(interest, "interest");
    }
}
