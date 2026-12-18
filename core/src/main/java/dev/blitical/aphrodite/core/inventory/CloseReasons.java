package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.jetbrains.annotations.NotNull;

/// Turns Paper's close reasons into Aphrodite's.
final class CloseReasons {

    private CloseReasons() {
    }

    static @NotNull CloseReason of(@NotNull InventoryCloseEvent.Reason reason) {
        return switch (reason) {
            case PLAYER -> CloseReason.PLAYER;
            case PLUGIN -> CloseReason.PLUGIN;
            case OPEN_NEW -> CloseReason.OPENED_OTHER;
            case DISCONNECT -> CloseReason.DISCONNECT;
            case DEATH -> CloseReason.DEATH;
            case TELEPORT -> CloseReason.TELEPORT;
            case CANT_USE, UNLOADED -> CloseReason.UNUSABLE;
            case UNKNOWN -> CloseReason.UNKNOWN;
        };
    }
}
