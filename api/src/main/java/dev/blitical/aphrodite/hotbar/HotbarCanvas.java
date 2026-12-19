package dev.blitical.aphrodite.hotbar;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.reactive.Signal;
import org.jetbrains.annotations.NotNull;

/// The **hotbar a [HotbarScreen] draws on**: 9 slots in one row, slot 0 on the left.
///
/// - What it shows is drawn over the player's real hotbar, which stays untouched underneath.
/// - Using a slot sends a [HotbarUse] to the element drawn there.
/// - **Only hotbar events reach it:** [HotbarUse] and [dev.blitical.aphrodite.event.lifecycle.ScreenCloseEvent].
///   Events published through [dev.blitical.aphrodite.event.Events], and Paper events, don't reach hotbar screens
///   yet. Listen to those outside, and change signals the hotbar reads.
/// - Owning thread only, like every canvas.
public interface HotbarCanvas extends Canvas<ItemCell> {

    /// Slots in a hotbar.
    int SLOTS = 9;

    /// Draws `element` in `slot`.
    ///
    /// @throws IllegalArgumentException if `slot` is not between 0 and 8
    default @NotNull LayerHandle slot(int slot, @NotNull Element<ItemCell> element) {
        return slot(slot, element, 0);
    }

    /// Draws `element` in `slot`, above layers with a lower `z`.
    ///
    /// @throws IllegalArgumentException if `slot` is not between 0 and 8
    @NotNull LayerHandle slot(int slot, @NotNull Element<ItemCell> element, int z);

    /// The slot the player holds, 0 to 8, following them as they scroll.
    @NotNull Signal<Integer> heldSlot();

    /// Closes this hotbar, giving the player their real one back.
    void close();
}
