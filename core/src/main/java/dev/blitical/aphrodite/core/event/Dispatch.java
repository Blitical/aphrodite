package dev.blitical.aphrodite.core.event;

import dev.blitical.aphrodite.event.Delivery;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.inventory.LiveSlot;
import dev.blitical.aphrodite.layout.Position;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One event on its way through a screen.
///
/// @param event the event
/// @param channel the bridge channel it came through, or null when delivered directly; see [Subscription]
/// @param viewer whose screen it is in
/// @param target where it was aimed, or null for the whole screen
/// @param late whether it was handed over from another thread
/// @param slot the live inventory slot it reached, or null
public record Dispatch(@NotNull Object event, @Nullable Object channel, @NotNull Player viewer,
        @Nullable Target target, boolean late, @Nullable LiveSlot slot) {

    public Dispatch {
        Objects.requireNonNull(event, "event");
        Objects.requireNonNull(viewer, "viewer");
    }

    /// An event Aphrodite delivers itself, like a click, aimed at the whole screen.
    public static @NotNull Dispatch direct(@NotNull Object event, @NotNull Player viewer) {
        return new Dispatch(event, null, viewer, null, false, null);
    }

    /// How the event reaches handlers at `cell`, or at no cell.
    @NotNull Delivery at(@Nullable Position cell) {
        return new ScreenDelivery(viewer, target, late, slot, cell);
    }
}
