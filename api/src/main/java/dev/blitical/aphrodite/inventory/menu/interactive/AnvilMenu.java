package dev.blitical.aphrodite.inventory.menu.interactive;

import dev.blitical.aphrodite.inventory.menu.MenuControls;
import dev.blitical.aphrodite.reactive.Signal;
import org.jetbrains.annotations.NotNull;

/// The controls of [dev.blitical.aphrodite.inventory.menu.MenuKind#ANVIL]: **a text field** and a level cost.
///
/// - The text field only works while [dev.blitical.aphrodite.inventory.menu.MenuSlots.Anvil#FIRST] holds an item,
///   and starts with that item's name.
/// - Nothing gets renamed: the result slot shows what your screen renders, so you can preview the text in it.
///
/// ```java
/// InventoryScreen.of(MenuKind.ANVIL, Component.text("Name your pet"), (ui, anvil) -> {
///     ui.slot(MenuSlots.Anvil.FIRST, Item.of(nameTag));
///     ui.slot(MenuSlots.Anvil.RESULT, Item.of(ui.computed(() -> named(anvil.text().get())))
///             .with(Item.onClick(click -> rename(pet, anvil.text().peek()))));
/// });
/// ```
public interface AnvilMenu extends MenuControls {

    /// What's in the **text field**, updated on every keystroke.
    @NotNull Signal<String> text();

    /// Sets the level cost shown under the slots. **The default is 0, which shows no cost at all.**
    ///
    /// - From 1 to 39 it shows "Enchantment Cost: `levels`", in red when the player has fewer levels.
    /// - From 40 the client shows "Too Expensive!" instead, except to creative players. That limit is built into the
    ///   client.
    /// - The cost only shows while the result slot holds an item. Negative values count as 0.
    /// - It is only shown: no levels are taken.
    ///
    /// @throws IllegalStateException if called from another thread
    void cost(@NotNull Signal<Integer> levels);
}
