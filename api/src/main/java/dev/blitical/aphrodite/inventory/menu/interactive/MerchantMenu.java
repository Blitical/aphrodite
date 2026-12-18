package dev.blitical.aphrodite.inventory.menu.interactive;

import dev.blitical.aphrodite.inventory.menu.MenuControls;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.List;
import java.util.function.IntConsumer;
import org.jetbrains.annotations.NotNull;

/// The controls of [dev.blitical.aphrodite.inventory.menu.MenuKind#MERCHANT]: **a scrolling list of [Trade]s** on
/// the left, drawn by the client.
///
/// - Picking a trade only tells you which one. **Nothing gets paid or moved**: the slots keep showing what your
///   screen renders.
/// - Changing the trades reopens the window, because the client only reads them when it opens.
///
/// ```java
/// InventoryScreen.of(MenuKind.MERCHANT, Component.text("Shop"), (ui, shop) -> {
///     MutableSignal<Integer> picked = ui.signal(0);
///     shop.trades(Signal.constant(List.of(Trade.of(sword, emeralds), Trade.of(bow, emeralds).soldOut())));
///     shop.onSelect(picked::set);
/// });
/// ```
public interface MerchantMenu extends MenuControls {

    /// Shows `trades` in the list, top to bottom. Empty by default.
    ///
    /// @throws IllegalStateException if called from another thread
    void trades(@NotNull Signal<List<Trade>> trades);

    /// Runs `action` with the trade's index, on the viewer's thread, when the player **picks a trade**.
    ///
    /// @throws IllegalStateException if called from another thread
    void onSelect(@NotNull IntConsumer action);
}
