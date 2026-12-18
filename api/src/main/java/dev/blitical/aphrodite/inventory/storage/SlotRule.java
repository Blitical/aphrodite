package dev.blitical.aphrodite.inventory.storage;

import java.util.Objects;
import java.util.function.Predicate;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// What **one slot of a [Storage]** takes from players, set with [Storage#rule(int, SlotRule)].
///
/// - Every way in follows it: clicks and drags on an [InputSlot], shift-clicks through [TransferRules], and
///   [Storage#add(ItemStack)].
/// - [Storage#set(int, ItemStack)] and [Storage#update(int, java.util.function.UnaryOperator)] ignore it, so code
///   can still put anything anywhere.
/// - Items already in a slot can always be taken out.
///
/// ```java
/// fuel.rule(0, SlotRule.ANY.accepts(item -> item.getType().isFuel()).limit(16));
/// ```
///
/// @param filter which items may go in. **It runs outside the storage's lock**, so it may read other storages.
/// @param limit  how many items the slot holds at most, below their own stack size
public record SlotRule(@NotNull Predicate<? super ItemStack> filter, int limit) {

    /// Takes any item, up to its stack size.
    public static final @NotNull SlotRule ANY = new SlotRule(item -> true, Integer.MAX_VALUE);

    /// @throws IllegalArgumentException if `limit` is less than 1
    public SlotRule {
        Objects.requireNonNull(filter, "filter");
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be at least 1, got " + limit);
        }
    }

    /// This rule, only taking items `accepted` allows.
    public @NotNull SlotRule accepts(@NotNull Predicate<? super ItemStack> accepted) {
        return new SlotRule(accepted, limit);
    }

    /// This rule, holding at most `items` items.
    ///
    /// @throws IllegalArgumentException if `items` is less than 1
    public @NotNull SlotRule limit(int items) {
        return new SlotRule(filter, items);
    }

    /// Whether `item` may go in.
    public boolean allows(@NotNull ItemStack item) {
        return filter.test(item);
    }

    /// How many of `item` the slot holds at most.
    public int capacity(@NotNull ItemStack item) {
        return Math.min(limit, item.getMaxStackSize());
    }
}
