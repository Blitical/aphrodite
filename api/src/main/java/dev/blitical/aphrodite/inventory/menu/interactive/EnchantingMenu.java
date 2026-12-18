package dev.blitical.aphrodite.inventory.menu.interactive;

import dev.blitical.aphrodite.inventory.menu.MenuControls;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.List;
import java.util.function.IntConsumer;
import org.bukkit.enchantments.EnchantmentOffer;
import org.jetbrains.annotations.NotNull;

/// The controls of [dev.blitical.aphrodite.inventory.menu.MenuKind#ENCHANTING_TABLE]: **3 offers to click**.
///
/// Nothing gets enchanted, and no levels or lapis are taken. But the game only accepts a click on offer `n` (counting
/// from 0) when all of these hold:
///
/// - [dev.blitical.aphrodite.inventory.menu.MenuSlots.Enchanting#ITEM] holds an item.
/// - [dev.blitical.aphrodite.inventory.menu.MenuSlots.Enchanting#LAPIS] holds at least `n + 1` lapis.
/// - The player has at least the offer's cost in levels, and at least `n + 1` levels. Creative players always can.
///
/// The client greys out the offers that fail these, so they look unclickable too.
///
/// ```java
/// table.offers(Signal.constant(List.of(new EnchantmentOffer(Enchantment.SHARPNESS, 1, 1))));
/// table.onSelect(offer -> buyUpgrade(offer));
/// ```
public interface EnchantingMenu extends MenuControls {

    /// Shows up to 3 `offers`, top to bottom. Missing ones show as empty rows.
    ///
    /// @throws IllegalStateException if called from another thread
    void offers(@NotNull Signal<List<EnchantmentOffer>> offers);

    /// Runs `action` with the offer's index, from 0 to 2, on the viewer's thread, when the player **clicks an
    /// offer**.
    ///
    /// @throws IllegalStateException if called from another thread
    void onSelect(@NotNull IntConsumer action);
}
