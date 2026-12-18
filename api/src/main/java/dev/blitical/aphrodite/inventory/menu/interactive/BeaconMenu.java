package dev.blitical.aphrodite.inventory.menu.interactive;

import dev.blitical.aphrodite.inventory.menu.MenuControls;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/// The controls of [dev.blitical.aphrodite.inventory.menu.MenuKind#BEACON]: **pick upgrades with the effect
/// buttons**.
///
/// No real beacon changes, and the payment is never taken. The buttons are the game's own, so they always show the
/// vanilla beacon effects; use them as labelled choices. The game only lets the player confirm when:
///
/// - [#levels(Signal)] unlocks the effect's row. At 0, every button is greyed out.
/// - [dev.blitical.aphrodite.inventory.menu.MenuSlots.Beacon#PAYMENT] holds an item, or "Done" stays greyed out.
/// - A primary effect is picked.
///
/// **Clicking "Done" closes the window**; that is the client's doing.
///
/// ```java
/// beacon.levels(Signal.constant(4));
/// beacon.onConfirm(choice -> choice.primary().ifPresent(effect -> buyUpgrade(effect)));
/// ```
public interface BeaconMenu extends MenuControls {

    /// How many pyramid levels the beacon acts as if it had, from 0 to 4. Levels 1 to 3 each unlock a row of primary
    /// effects, and 4 unlocks the secondary ones.
    ///
    /// @throws IllegalStateException if called from another thread
    void levels(@NotNull Signal<Integer> levels);

    /// Shows `choice` as the picked effects, like the upgrade the player owns already.
    ///
    /// @throws IllegalStateException if called from another thread
    void selected(@NotNull Signal<BeaconChoice> choice);

    /// Runs `action` on the viewer's thread when the player **clicks "Done"**.
    ///
    /// @throws IllegalStateException if called from another thread
    void onConfirm(@NotNull Consumer<? super BeaconChoice> action);
}
