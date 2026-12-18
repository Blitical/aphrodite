package dev.blitical.aphrodite.inventory.menu;

import dev.blitical.aphrodite.reactive.Signal;
import org.jetbrains.annotations.NotNull;

/// The controls of [MenuKind#BREWING_STAND]: **two free progress bars**.
///
/// Nothing brews. The bars show whatever your signals say.
public interface BrewingMenu extends MenuControls {

    /// Fills the **brewing arrow**, from `0.0` (hidden) to `1.0` (full). Values outside are clamped.
    ///
    /// @throws IllegalStateException if called from another thread
    void brewing(@NotNull Signal<Double> progress);

    /// Fills the **blaze powder bar**, from `0.0` (empty) to `1.0` (full), in 20 steps. Values outside are clamped.
    ///
    /// @throws IllegalStateException if called from another thread
    void fuel(@NotNull Signal<Double> fuel);
}
