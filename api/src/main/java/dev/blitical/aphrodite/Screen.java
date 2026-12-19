package dev.blitical.aphrodite;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Something a player can **open**: an inventory screen, a dialog, or a screen drawn on their hotbar.
///
/// - A screen is a reusable description. **Create it once, open it for as many players as you like.**
/// - Each open runs the screen's setup for that viewer, so state created there belongs to them.
/// - Every screen tells its elements it is closing with a [dev.blitical.aphrodite.event.lifecycle.ScreenCloseEvent].
public interface Screen {

    /// Opens this screen for `viewer`. **Any thread:** opening always happens on the viewer's own thread.
    ///
    /// Called from an event handler of the screen `viewer` has open, like a click handler, it opens on the next tick,
    /// because changing windows while the game handles a click is unsafe.
    ///
    /// @throws IllegalStateException if Aphrodite isn't running
    void open(@NotNull Player viewer);
}
