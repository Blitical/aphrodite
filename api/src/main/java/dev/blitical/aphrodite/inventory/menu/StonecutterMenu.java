package dev.blitical.aphrodite.inventory.menu;

import java.util.function.Consumer;
import org.bukkit.inventory.StonecuttingRecipe;
import org.jetbrains.annotations.NotNull;

/// The controls of [MenuKind#STONECUTTER].
///
/// **The recipe list comes from the game**: it shows the real stonecutting recipes for the item in
/// [MenuSlots.Stonecutter#INPUT]. You can't put your own options in it.
public interface StonecutterMenu extends MenuControls {

    /// Runs `action` on the viewer's thread when the player **picks a recipe**.
    ///
    /// @throws IllegalStateException if called from another thread
    void onSelect(@NotNull Consumer<? super StonecuttingRecipe> action);
}
