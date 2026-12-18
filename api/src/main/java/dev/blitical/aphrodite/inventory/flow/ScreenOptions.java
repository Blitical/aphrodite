package dev.blitical.aphrodite.inventory.flow;

import org.jetbrains.annotations.NotNull;

/// How an inventory screen behaves **around closing and pausing**. Set them with
/// [dev.blitical.aphrodite.inventory.InventoryScreen#builder(dev.blitical.aphrodite.inventory.menu.MenuKind)].
///
/// - **Paused** means another screen was pushed over this one. By default its signals and effects keep running, so
///   it shows current data when the player comes back. `freezesWhilePaused` holds its effects back instead.
/// - **Not closable** means the player can't close it themselves: it opens again right away. Buttons and signals can
///   still close it, see
///   [dev.blitical.aphrodite.inventory.InventoryCanvas#closable(dev.blitical.aphrodite.reactive.Signal)].
/// - **A strict lock** also opens it again when another plugin closes it or opens something else.
///
/// @param freezesWhilePaused whether effects wait while another screen is pushed over this one
/// @param closable whether the player can close it at first
/// @param strictLock whether a lock also holds against other plugins
public record ScreenOptions(boolean freezesWhilePaused, boolean closable, boolean strictLock) {

    public static final @NotNull ScreenOptions DEFAULT = new ScreenOptions(false, true, false);

    public @NotNull ScreenOptions freezeWhilePaused() {
        return new ScreenOptions(true, closable, strictLock);
    }

    public @NotNull ScreenOptions closable(boolean playerCanClose) {
        return new ScreenOptions(freezesWhilePaused, playerCanClose, strictLock);
    }

    public @NotNull ScreenOptions strict() {
        return new ScreenOptions(freezesWhilePaused, closable, true);
    }
}
