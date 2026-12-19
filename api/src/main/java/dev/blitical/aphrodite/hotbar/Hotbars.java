package dev.blitical.aphrodite.hotbar;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Opens and closes [HotbarScreen]s. Usually you call [HotbarScreen#open(Player)], which ends up here.
public interface Hotbars {

    /// Opens `screen` on `viewer`'s hotbar, closing the one open there. **Any thread:** it opens on the viewer's
    /// own thread.
    ///
    /// @throws IllegalStateException if PacketEvents is missing, or Aphrodite is shutting down
    void open(@NotNull HotbarScreen screen, @NotNull Player viewer);

    /// Closes the hotbar screen `viewer` has open, if any. **Any thread.**
    void close(@NotNull Player viewer);

    /// Whether `viewer` has a hotbar screen open. **Any thread.**
    boolean isOpen(@NotNull Player viewer);
}
