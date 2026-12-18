package dev.blitical.aphrodite.core.event;

import dev.blitical.aphrodite.event.Target;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Hands resolved events to the screen a viewer has open.
@FunctionalInterface
public interface ScreenRouter {

    /// Delivers `event` to `viewer`'s screen **on the viewer's own thread**, right away when called there. **Any
    /// thread.** Viewers without a screen are skipped.
    ///
    /// @param target where in the screen it is aimed, or null for the whole screen
    /// @param channel the bridge channel it came through, or null when published directly
    void route(@NotNull Player viewer, @NotNull Object event, @Nullable Target target, @Nullable Object channel);
}
