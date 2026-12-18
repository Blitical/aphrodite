package dev.blitical.aphrodite.inventory.storage;

import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A **virtual inventory** whose slots are signals, like a backpack or a trade offer.
///
/// - Show its slots with [InputSlot], so players can put items in and take them out.
/// - Every change is **atomic**, so two players clicking the same slot never duplicate or lose items.
/// - **Any thread** may change it. Its slot signals belong to the scope it was created in, and update there a moment
///   later when the change came from elsewhere.
/// - It keeps **its own copies**, and hands out copies, so changing an item you got from it changes nothing.
/// - It doesn't save itself. Read [#contents()] when you want to store it.
///
/// ```java
/// Storage backpack = Storage.create(reactive.shared(), 27);
/// ui.pane(canvas -> {
///     for (int slot = 0; slot < backpack.size(); slot++) {
///         canvas.set(slot % 9, slot / 9, InputSlot.of(backpack, slot));
///     }
/// }, Position.ORIGIN, Area.of(9, 3));
/// ```
public final class Storage {

    private final @Nullable ItemStack @NotNull [] items;
    private final @NotNull List<MutableSignal<Optional<ItemStack>>> slots;

    private Storage(@NotNull Scope scope, int size) {
        Objects.requireNonNull(scope, "scope");
        this.items = new ItemStack[size];
        List<MutableSignal<Optional<ItemStack>>> created = new ArrayList<>(size);
        for (int slot = 0; slot < size; slot++) {
            created.add(scope.signal(Optional.empty()));
        }
        this.slots = List.copyOf(created);
    }

    /// An empty storage of `size` slots, whose signals live in `scope`.
    ///
    /// @throws IllegalArgumentException if `size` is less than 1
    public static @NotNull Storage create(@NotNull Scope scope, int size) {
        if (size < 1) {
            throw new IllegalArgumentException("A storage needs at least one slot, got " + size);
        }
        return new Storage(scope, size);
    }

    public int size() {
        return items.length;
    }

    /// What `slot` holds, following every change. **Don't change the item you read**: it is the signal's own.
    ///
    /// @throws IndexOutOfBoundsException if `slot` is outside this storage
    public @NotNull Signal<Optional<ItemStack>> slot(int slot) {
        return slots.get(slot);
    }

    /// A copy of what `slot` holds right now, or null if it is empty.
    ///
    /// @throws IndexOutOfBoundsException if `slot` is outside this storage
    public synchronized @Nullable ItemStack get(int slot) {
        return copyOf(items[Objects.checkIndex(slot, items.length)]);
    }

    /// Puts `item` in `slot`, replacing what was there. Null or an empty item empties it.
    ///
    /// @throws IndexOutOfBoundsException if `slot` is outside this storage
    public synchronized void set(int slot, @Nullable ItemStack item) {
        write(Objects.checkIndex(slot, items.length), copyOf(item));
    }

    /// Replaces what `slot` holds with what `change` makes of it, **atomically**.
    ///
    /// - `change` gets a copy of the item, or null if the slot is empty, and returns the new item or null.
    /// - It runs while the storage is locked, so **keep it quick** and don't touch other storages in it.
    ///
    /// @return a copy of the new item, or null if the slot is now empty
    /// @throws IndexOutOfBoundsException if `slot` is outside this storage
    public synchronized @Nullable ItemStack update(int slot, @NotNull UnaryOperator<@Nullable ItemStack> change) {
        Objects.requireNonNull(change, "change");
        int checked = Objects.checkIndex(slot, items.length);
        ItemStack next = copyOf(change.apply(copyOf(items[checked])));
        write(checked, next);
        return copyOf(next);
    }

    /// Adds `item`, **topping up similar stacks first**, then filling empty slots.
    ///
    /// @return a copy of what didn't fit, or null if everything fit
    public synchronized @Nullable ItemStack add(@NotNull ItemStack item) {
        Objects.requireNonNull(item, "item");
        if (item.isEmpty()) {
            return null;
        }
        int left = item.getAmount();
        int max = item.getMaxStackSize();
        for (int slot = 0; slot < items.length && left > 0; slot++) {
            ItemStack held = items[slot];
            if (held != null && held.isSimilar(item) && held.getAmount() < max) {
                int moved = Math.min(left, max - held.getAmount());
                ItemStack topped = held.clone();
                topped.setAmount(held.getAmount() + moved);
                write(slot, topped);
                left -= moved;
            }
        }
        for (int slot = 0; slot < items.length && left > 0; slot++) {
            if (items[slot] == null) {
                int moved = Math.min(left, max);
                ItemStack placed = item.clone();
                placed.setAmount(moved);
                write(slot, placed);
                left -= moved;
            }
        }
        return left == 0 ? null : item.asQuantity(left);
    }

    /// Copies of every slot, in order. Empty slots are null.
    public synchronized @NotNull List<@Nullable ItemStack> contents() {
        return Arrays.stream(items).map(Storage::copyOf).toList();
    }

    /// Empties every slot.
    public synchronized void clear() {
        for (int slot = 0; slot < items.length; slot++) {
            write(slot, null);
        }
    }

    /// Called while locked, so the slot signals hear changes **in the order they happened**.
    private void write(int slot, @Nullable ItemStack item) {
        items[slot] = item;
        slots.get(slot).set(Optional.ofNullable(copyOf(item)));
    }

    private static @Nullable ItemStack copyOf(@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? null : item.clone();
    }
}
