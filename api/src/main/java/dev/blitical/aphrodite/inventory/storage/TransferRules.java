package dev.blitical.aphrodite.inventory.storage;

import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.inventory.ClickArea;
import dev.blitical.aphrodite.inventory.InventoryClick;
import java.util.Objects;
import java.util.function.Predicate;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// Where **shift-clicking an item in the player's own inventory** sends it, instead of nowhere.
///
/// - It tops up similar stacks in the slots first, then fills empty ones, in order.
/// - What doesn't fit stays in the player's inventory.
/// - Subscribe it on the screen. Several rules are tried in the order they were subscribed, until one takes
///   something.
///
/// ```java
/// ui.on(InventoryClick.class, TransferRules.into(fuel).accepts(item -> item.getType().isFuel()));
/// ui.on(InventoryClick.class, TransferRules.into(ingredients));
/// ```
///
/// @param storage where items go
/// @param from    the first slot of `storage` that takes items
/// @param to      the slot after the last one that takes items
/// @param filter  which items go there
/// @param limit   how many items each slot holds at most, below their own stack size
public record TransferRules(@NotNull Storage storage, int from, int to, @NotNull Predicate<? super ItemStack> filter,
        int limit) implements EventHandler<InventoryClick> {

    /// @throws IndexOutOfBoundsException if `from` to `to` isn't a range inside `storage`
    /// @throws IllegalArgumentException if `limit` is less than 1
    public TransferRules {
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(filter, "filter");
        Objects.checkFromToIndex(from, to, storage.size());
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be at least 1, got " + limit);
        }
    }

    /// Sends shift-clicked items into every slot of `storage`.
    public static @NotNull TransferRules into(@NotNull Storage storage) {
        return new TransferRules(storage, 0, storage.size(), item -> true, Integer.MAX_VALUE);
    }

    /// This rule, only for slots `start` up to, but not including, `end`.
    ///
    /// @throws IndexOutOfBoundsException if that isn't a range inside the storage
    public @NotNull TransferRules slots(int start, int end) {
        return new TransferRules(storage, start, end, filter, limit);
    }

    /// This rule, only for items `accepted` allows.
    public @NotNull TransferRules accepts(@NotNull Predicate<? super ItemStack> accepted) {
        return new TransferRules(storage, from, to, accepted, limit);
    }

    /// This rule, putting at most `items` items in each slot.
    ///
    /// @throws IllegalArgumentException if `items` is less than 1
    public @NotNull TransferRules limit(int items) {
        return new TransferRules(storage, from, to, filter, items);
    }

    @Override
    public @NotNull Propagation handle(@NotNull InventoryClick click) {
        if (click.area() != ClickArea.PLAYER || !click.type().isShiftClick()) {
            return Propagation.PASS;
        }
        InventoryView view = click.viewer().getOpenInventory();
        ItemStack item = view.getItem(click.rawSlot());
        if (item == null || item.isEmpty() || !filter.test(item)) {
            return Propagation.PASS;
        }

        int left = fill(item.clone(), true);
        left = fill(item.asQuantity(left), false);
        if (left == item.getAmount()) {
            return Propagation.PASS;
        }
        view.setItem(click.rawSlot(), left == 0 ? null : item.asQuantity(left));
        return Propagation.CONSUME;
    }

    /// Moves as much of `item` as fits into similar stacks, or into empty slots.
    ///
    /// @return how many are left
    private int fill(@NotNull ItemStack item, boolean topUp) {
        int left = item.getAmount();
        int capacity = Math.min(limit, item.getMaxStackSize());
        for (int slot = from; slot < to && left > 0; slot++) {
            int[] moved = {0};
            int remaining = left;
            storage.update(slot, held -> {
                boolean fits = topUp ? held != null && held.isSimilar(item) : held == null;
                if (!fits) {
                    return held;
                }
                int existing = held == null ? 0 : held.getAmount();
                moved[0] = Math.clamp(capacity - existing, 0, remaining);
                return moved[0] == 0 ? held : item.asQuantity(existing + moved[0]);
            });
            left -= moved[0];
        }
        return left;
    }
}
