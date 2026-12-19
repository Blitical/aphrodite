package dev.blitical.aphrodite.hotbar;

import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// A player **used the hotbar slot they hold**. Aimed at that slot, so the element drawn there hears it first.
///
/// - The vanilla action never happens: no block placed, no item dropped, no hands swapped.
/// - Listen with `Item.onUse` or `on(HotbarUse.class, ...)`.
///
/// @param viewer who used it
/// @param slot the held slot, 0 to 8
/// @param action what they pressed
public record HotbarUse(@NotNull Player viewer, int slot, @NotNull HotbarAction action) {

    public HotbarUse {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(action, "action");
        Objects.checkIndex(slot, HotbarCanvas.SLOTS);
    }

    public boolean isRightClick() {
        return action == HotbarAction.RIGHT_CLICK;
    }

    public boolean isLeftClick() {
        return action == HotbarAction.LEFT_CLICK;
    }
}
