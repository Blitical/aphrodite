package dev.blitical.aphrodite.flow;

import org.jetbrains.annotations.NotNull;

/// How a screen behaves **around closing and pausing**. Set them with
/// [dev.blitical.aphrodite.inventory.InventoryScreen#builder(dev.blitical.aphrodite.inventory.menu.MenuKind)] or
/// [dev.blitical.aphrodite.dialog.DialogScreen#builder(net.kyori.adventure.text.Component)].
///
/// - **Paused** means another screen was pushed over this one. By default its signals and effects keep running, so
///   it shows current data when the player comes back. `freezesWhilePaused` holds its effects back instead.
/// - **Not closable** means the player can't close it themselves: it opens again right away. Buttons and signals can
///   still close it, see
///   [dev.blitical.aphrodite.inventory.InventoryCanvas#closable(dev.blitical.aphrodite.reactive.Signal)].
/// - **A strict lock** also opens it again when another plugin closes it or opens something else. Dialogs have
///   none: the game never says when another plugin replaces one.
/// - A dialog that isn't closable **ignores Escape** and keeps its exit button from closing it.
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
