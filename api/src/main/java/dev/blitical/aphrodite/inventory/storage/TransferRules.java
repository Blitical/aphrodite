package dev.blitical.aphrodite.inventory.storage;

import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.inventory.ClickArea;
import dev.blitical.aphrodite.inventory.InventoryClick;
import java.util.Objects;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// Where **shift-clicking an item in the player's own inventory** sends it, instead of nowhere.
///
/// - It tops up similar stacks in the slots first, then fills empty ones, in order.
/// - What doesn't fit stays in the player's inventory.
/// - Each slot's [SlotRule] decides what it takes, just like for clicks on an [InputSlot].
/// - Clicks Paper or another plugin already refused move nothing.
/// - Subscribe it on the screen. Several rules are tried in the order they were subscribed, until one takes
///   something.
///
/// ```java
/// ui.on(InventoryClick.class, TransferRules.into(fuel));
/// ui.on(InventoryClick.class, TransferRules.into(ingredients).slots(0, 3));
/// ```
///
/// @param storage where items go
/// @param from    the first slot of `storage` that takes items
/// @param to      the slot after the last one that takes items
public record TransferRules(@NotNull Storage storage, int from, int to) implements EventHandler<InventoryClick> {

    /// @throws IndexOutOfBoundsException if `from` to `to` isn't a range inside `storage`
    public TransferRules {
        Objects.requireNonNull(storage, "storage");
        Objects.checkFromToIndex(from, to, storage.size());
    }

    /// Sends shift-clicked items into every slot of `storage`.
    public static @NotNull TransferRules into(@NotNull Storage storage) {
        return new TransferRules(storage, 0, storage.size());
    }

    /// This rule, only for slots `start` up to, but not including, `end`.
    ///
    /// @throws IndexOutOfBoundsException if that isn't a range inside the storage
    public @NotNull TransferRules slots(int start, int end) {
        return new TransferRules(storage, start, end);
    }

    @Override
    public @NotNull Propagation handle(@NotNull InventoryClick click) {
        if (click.area() != ClickArea.PLAYER || !click.type().isShiftClick()) {
            return Propagation.PASS;
        }
        InventoryView view = click.viewer().getOpenInventory();
        ItemStack item = view.getItem(click.rawSlot());
        if (click.denied() || item == null || item.isEmpty()) {
            return Propagation.PASS;
        }

        int left = storage.insert(item, storage.capacities(item, from, to), from);
        if (left == item.getAmount()) {
            return Propagation.PASS;
        }
        view.setItem(click.rawSlot(), left == 0 ? null : item.asQuantity(left));
        return Propagation.CONSUME;
    }
}
