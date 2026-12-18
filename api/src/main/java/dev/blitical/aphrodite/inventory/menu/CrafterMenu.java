package dev.blitical.aphrodite.inventory.menu;

import dev.blitical.aphrodite.reactive.Signal;
import org.jetbrains.annotations.NotNull;

/// The controls of [MenuKind#CRAFTER]: **slots that look disabled**, with a red cross.
///
/// - Its result slot is [MenuSlots.Crafter#RESULT], and shows what your screen renders there.
/// - **Clicking an empty slot toggles its cross on the player's screen only.** The game sends no event for it, so
///   give such cells an item if the cross must stay right.
///
/// ```java
/// for (int slot = 0; slot < 9; slot++) {
///     MutableSignal<Boolean> off = ui.signal(false);
///     crafter.disabled(slot, off);
///     ui.slot(slot, Item.of(lever).with(Item.onClick(click -> off.update(state -> !state))));
/// }
/// ```
public interface CrafterMenu extends MenuControls {

    /// Shows a red cross on `slot` while `disabled` is true.
    ///
    /// @throws IllegalArgumentException if `slot` is not between 0 and 8
    /// @throws IllegalStateException if called from another thread
    void disabled(int slot, @NotNull Signal<Boolean> disabled);
}
