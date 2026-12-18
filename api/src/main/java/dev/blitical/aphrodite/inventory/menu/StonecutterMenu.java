package dev.blitical.aphrodite.inventory.menu;

import dev.blitical.aphrodite.reactive.Signal;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.StonecuttingRecipe;
import org.jetbrains.annotations.NotNull;

/// The controls of [MenuKind#STONECUTTER].
///
/// - **By default the recipe list comes from the game**: it shows the real stonecutting recipes for the item in
///   [MenuSlots.Stonecutter#INPUT]. Picks arrive at [#onSelect(Consumer)].
/// - **With PacketEvents, [#options(Signal)] fills it with any items you like.** Picks then arrive at
///   [#onPick(IntConsumer)].
///
/// ```java
/// stonecutter.options(Signal.constant(List.of(swordUpgrade, pickaxeUpgrade)));
/// stonecutter.onPick(index -> chosen.set(index));
/// ```
public interface StonecutterMenu extends MenuControls {

    /// Runs `action` on the viewer's thread when the player **picks a real recipe**.
    ///
    /// @throws IllegalStateException if called from another thread
    void onSelect(@NotNull Consumer<? super StonecuttingRecipe> action);

    /// Shows `options` as the recipe buttons instead of the real recipes, in order. **Needs PacketEvents.**
    ///
    /// - The game only lists options while [MenuSlots.Stonecutter#INPUT] holds an item.
    /// - Only this player sees them. Their real recipe list comes back when the screen closes.
    /// - The result slot shows whatever you render there, not the picked option.
    /// - **At most 128 options** are shown, because the game can't pick past that. Extra ones are left out.
    ///
    /// @throws IllegalStateException if PacketEvents is missing (also logged as severe), or if called from another
    ///         thread
    void options(@NotNull Signal<List<ItemStack>> options);

    /// Runs `action` with the index of the option the player clicks, from 0, on the viewer's thread. Only fires for
    /// [#options(Signal)].
    ///
    /// @throws IllegalStateException if called from another thread
    void onPick(@NotNull IntConsumer action);
}
