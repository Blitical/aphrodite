package dev.blitical.aphrodite.event;

import dev.blitical.aphrodite.inventory.LiveSlot;
import dev.blitical.aphrodite.layout.Position;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// How one event reached a handler.
public interface Delivery {

    /// The player whose screen got the event.
    @NotNull Player viewer();

    /// Where the event was aimed, or empty when it went to the whole screen.
    @NotNull Optional<Target> target();

    /// Whether the event fired on another thread and was **handed over to the viewer's thread**.
    ///
    /// By then the code that fired it has moved on, so **cancelling it has no effect**. Packets always arrive late,
    /// and so do Bukkit events fired outside the viewer's region on Folia.
    boolean late();

    /// The cell the event hit, **in the coordinates of whoever subscribed**: `0, 0` is an element's own cell, or the
    /// top-left corner of a canvas or pane. Empty for events aimed at the whole screen.
    @NotNull Optional<Position> cell();

    /// This delivery with [#cell()] set to `cell`, for canvases that move cells around, like a rotated pane.
    @NotNull Delivery atCell(@NotNull Position cell);

    /// The inventory slot the event reached, with the item that is really in it. Empty for events aimed at the whole
    /// screen, and for screens that aren't inventories.
    @NotNull Optional<LiveSlot> slot();
}
