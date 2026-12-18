package dev.blitical.aphrodite.inventory.storage;

import dev.blitical.aphrodite.inventory.ItemIds;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReferenceArray;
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
/// - It keeps **its own copies**, and hands out copies, so changing an item you got from it changes nothing. Items
///   coming in lose the id a screen stamped on them, so they stack with their plain twins again.
/// - Each slot has a [SlotRule] deciding what players may put in, [SlotRule#ANY] unless [#rule(int, SlotRule)]
///   changes it.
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
    private final @NotNull AtomicReferenceArray<SlotRule> rules;

    private Storage(@NotNull Scope scope, int size) {
        Objects.requireNonNull(scope, "scope");
        this.items = new ItemStack[size];
        this.rules = new AtomicReferenceArray<>(size);
        for (int slot = 0; slot < size; slot++) {
            rules.set(slot, SlotRule.ANY);
        }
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

    /// What players may put in `slot`.
    ///
    /// @throws IndexOutOfBoundsException if `slot` is outside this storage
    public @NotNull SlotRule rule(int slot) {
        return rules.get(Objects.checkIndex(slot, items.length));
    }

    /// Makes `slot` follow `rule` from now on. Items already in it stay.
    ///
    /// @throws IndexOutOfBoundsException if `slot` is outside this storage
    public void rule(int slot, @NotNull SlotRule rule) {
        rules.set(Objects.checkIndex(slot, items.length), Objects.requireNonNull(rule, "rule"));
    }

    /// Makes every slot follow `rule` from now on.
    public void rule(@NotNull SlotRule rule) {
        Objects.requireNonNull(rule, "rule");
        for (int slot = 0; slot < items.length; slot++) {
            rules.set(slot, rule);
        }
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
        write(Objects.checkIndex(slot, items.length), ingress(item));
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
        ItemStack next = ingress(change.apply(copyOf(items[checked])));
        write(checked, next);
        return copyOf(next);
    }

    /// Adds `item` to the slots whose [SlotRule] takes it, **topping up similar stacks first**, then filling empty
    /// slots.
    ///
    /// @return a copy of what didn't fit, or null if everything fit
    public @Nullable ItemStack add(@NotNull ItemStack item) {
        Objects.requireNonNull(item, "item");
        ItemStack incoming = ingress(item);
        if (incoming == null) {
            return null;
        }
        int left = insert(incoming, capacities(incoming, 0, items.length), 0);
        return left == 0 ? null : incoming.asQuantity(left);
    }

    /// How many of `item` each slot from `from` to `to` may hold, 0 where its rule refuses it. The filters run here,
    /// **outside the lock**.
    int @NotNull [] capacities(@NotNull ItemStack item, int from, int to) {
        int[] capacities = new int[to - from];
        for (int slot = from; slot < to; slot++) {
            SlotRule rule = rules.get(slot);
            capacities[slot - from] = rule.allows(item) ? rule.capacity(item) : 0;
        }
        return capacities;
    }

    /// Moves as much of `item` as `capacities` allow into the slots from `from` on, **atomically**: similar stacks
    /// first, then empty slots.
    ///
    /// @return how many are left
    synchronized int insert(@NotNull ItemStack item, int @NotNull [] capacities, int from) {
        ItemStack clean = Objects.requireNonNull(ingress(item), "item");
        int left = fill(clean, clean.getAmount(), capacities, from, true);
        return fill(clean, left, capacities, from, false);
    }

    private int fill(@NotNull ItemStack item, int amount, int @NotNull [] capacities, int from, boolean topUp) {
        int left = amount;
        for (int index = 0; index < capacities.length && left > 0; index++) {
            int slot = from + index;
            ItemStack held = items[slot];
            boolean fits = topUp ? held != null && held.isSimilar(item) : held == null;
            int existing = held == null ? 0 : held.getAmount();
            int moved = fits ? Math.clamp(capacities[index] - existing, 0, left) : 0;
            if (moved > 0) {
                write(slot, item.asQuantity(existing + moved));
                left -= moved;
            }
        }
        return left;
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

    /// Called while locked. The signal is told to **read the slot again on its own thread**, instead of being handed
    /// this item, so a queued write from another thread can never land after a newer one.
    private void write(int slot, @Nullable ItemStack item) {
        items[slot] = item;
        slots.get(slot).update(shown -> Optional.ofNullable(get(slot)));
    }

    private static @Nullable ItemStack copyOf(@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? null : item.clone();
    }

    /// A copy of `item` without the id a screen stamped on it, or null if it is empty.
    private static @Nullable ItemStack ingress(@Nullable ItemStack item) {
        ItemStack copy = copyOf(item);
        if (copy != null && copy.getPersistentDataContainer().has(ItemIds.KEY)) {
            copy.editPersistentDataContainer(container -> container.remove(ItemIds.KEY));
        }
        return copy;
    }
}
