package dev.blitical.aphrodite.inventory;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Opens screens. Usually you call [InventoryScreen#open(Player)], which ends up here.
public interface Screens {

    /// Opens `screen` for `viewer`, on the viewer's own thread. **Any thread.**
    ///
    /// If the setup throws, the screen isn't opened:
    ///
    /// - **Called on the viewer's thread:** the exception reaches you.
    /// - **Called from another thread:** the exception is logged.
    void open(@NotNull InventoryScreen screen, @NotNull Player viewer);
}
