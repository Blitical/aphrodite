package dev.blitical.aphrodite.inventory.menu;

import dev.blitical.aphrodite.reactive.Signal;
import org.jetbrains.annotations.NotNull;

/// The controls of [MenuKind#FURNACE], [MenuKind#BLAST_FURNACE] and [MenuKind#SMOKER]: **two free progress bars**.
///
/// Nothing smelts. The arrow and flame show whatever your signals say.
///
/// ```java
/// InventoryScreen.of(MenuKind.FURNACE, Component.text("Upgrading..."), (ui, furnace) -> {
///     furnace.cooking(upgradeProgress);
///     furnace.burning(ui.computed(() -> coins.get() / 1000.0));
/// });
/// ```
public interface FurnaceMenu extends MenuControls {

    /// Fills the **arrow** from left to right, from `0.0` (empty) to `1.0` (full). Values outside are clamped.
    ///
    /// @throws IllegalStateException if called from another thread
    void cooking(@NotNull Signal<Double> progress);

    /// Fills the **flame**, from `0.0` (out) to `1.0` (full). Values outside are clamped.
    ///
    /// @throws IllegalStateException if called from another thread
    void burning(@NotNull Signal<Double> fuel);
}
