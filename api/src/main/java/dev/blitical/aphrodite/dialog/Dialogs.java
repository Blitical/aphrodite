package dev.blitical.aphrodite.dialog;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Opens and closes [DialogScreen]s. Usually you call [DialogScreen#open(Player)], which ends up here.
public interface Dialogs {

    /// Opens `screen` for `viewer`, over whatever they look at. **Any thread:** it opens on the viewer's own thread.
    ///
    /// @throws IllegalStateException if Aphrodite is shutting down
    void open(@NotNull DialogScreen screen, @NotNull Player viewer);

    /// Closes the dialog `viewer` has open, if any, and the screens below it. **Any thread.**
    void close(@NotNull Player viewer);

    /// Whether `viewer` has a dialog screen open. **Any thread.**
    boolean isOpen(@NotNull Player viewer);
}
