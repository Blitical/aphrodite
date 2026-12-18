package dev.blitical.aphrodite.inventory.storage;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.inventory.InventoryClick;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.click.InventoryDrag;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A slot players can **put items into and take items out of**, backed by one slot of a [Storage].
///
/// - The screen still owns the window: every click is **worked out on the server** and written to the storage, so
///   nothing a client claims can duplicate items.
/// - It handles picking up, placing, splitting with right click, swapping, shift-clicking into the player's
///   inventory, number keys, the offhand key, dropping, and drags across it.
/// - Double-click collecting is ignored.
/// - [#accepts(Predicate)] and [#limit(int)] decide what may go in.
///
/// ```java
/// ui.slot(13, InputSlot.of(furnaceFuel, 0).accepts(item -> item.getType().isFuel()), 1);
/// ```
///
/// @param storage what holds the item
/// @param index   which slot of `storage` this is
/// @param filter  which items may be put in
/// @param limit   how many items the slot holds at most, below their own stack size
public record InputSlot(@NotNull Storage storage, int index, @NotNull Predicate<? super ItemStack> filter, int limit)
        implements Element<ItemCell> {

    private static final int NO_LIMIT = Integer.MAX_VALUE;
    /// Told apart by identity: returned when a swap didn't happen, since null means "the slot was empty".
    private static final @NotNull ItemStack MISMATCH = ItemStack.empty();

    /// @throws IndexOutOfBoundsException if `index` is outside `storage`
    /// @throws IllegalArgumentException if `limit` is less than 1
    public InputSlot {
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(filter, "filter");
        Objects.checkIndex(index, storage.size());
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be at least 1, got " + limit);
        }
    }

    /// Slot `index` of `storage`, taking any item.
    ///
    /// @throws IndexOutOfBoundsException if `index` is outside `storage`
    public static @NotNull InputSlot of(@NotNull Storage storage, int index) {
        return new InputSlot(storage, index, item -> true, NO_LIMIT);
    }

    /// This slot, only taking items `accepted` allows. Items already in it can still be taken out.
    public @NotNull InputSlot accepts(@NotNull Predicate<? super ItemStack> accepted) {
        return new InputSlot(storage, index, accepted, limit);
    }

    /// This slot, holding at most `items` items.
    ///
    /// @throws IllegalArgumentException if `items` is less than 1
    public @NotNull InputSlot limit(int items) {
        return new InputSlot(storage, index, filter, items);
    }

    @Override
    public @NotNull Signal<ItemCell> render(@NotNull RenderContext context) {
        Signal<Optional<ItemStack>> held = storage.slot(index);
        context.on(InventoryClick.class, click -> {
            click(click);
            return Propagation.CONSUME;
        });
        context.on(InventoryDrag.class, drag -> {
            drag(drag);
            return Propagation.CONSUME;
        });
        return context.computed(() -> held.get().map(ItemCell::item).orElse(ItemCell.empty()));
    }

    private void click(@NotNull InventoryClick click) {
        Player viewer = click.viewer();
        switch (click.type()) {
            case LEFT -> exchange(viewer, false);
            case RIGHT -> exchange(viewer, true);
            case SHIFT_LEFT, SHIFT_RIGHT -> moveToInventory(viewer);
            case NUMBER_KEY -> swapWithHotbar(viewer, click.hotbarButton());
            case SWAP_OFFHAND -> swapWithOffhand(viewer);
            case DROP -> drop(viewer, false);
            case CONTROL_DROP -> drop(viewer, true);
            default -> {
            }
        }
    }

    /// A plain click: picks up, places, tops up or swaps, like a chest slot. `single` moves half or one.
    private void exchange(@NotNull Player viewer, boolean single) {
        ItemStack cursor = copyOf(viewer.getItemOnCursor());
        ItemStack[] nextCursor = {cursor};
        storage.update(index, held -> {
            if (cursor == null) {
                if (held == null) {
                    return null;
                }
                int taken = single ? (held.getAmount() + 1) / 2 : held.getAmount();
                nextCursor[0] = held.asQuantity(taken);
                return taken == held.getAmount() ? null : held.asQuantity(held.getAmount() - taken);
            }
            if (!filter.test(cursor)) {
                return held;
            }
            int capacity = capacity(cursor);
            if (held == null || held.isSimilar(cursor)) {
                int existing = held == null ? 0 : held.getAmount();
                int moved = Math.min(single ? 1 : cursor.getAmount(), capacity - existing);
                if (moved <= 0) {
                    return held;
                }
                nextCursor[0] = moved == cursor.getAmount() ? null : cursor.asQuantity(cursor.getAmount() - moved);
                return cursor.asQuantity(existing + moved);
            }
            if (cursor.getAmount() > capacity) {
                return held;
            }
            nextCursor[0] = held;
            return cursor;
        });
        viewer.setItemOnCursor(nextCursor[0]);
    }

    /// Moves the whole stack into the player's inventory. What doesn't fit stays, or goes elsewhere in the storage.
    private void moveToInventory(@NotNull Player viewer) {
        ItemStack[] moving = {null};
        storage.update(index, held -> {
            moving[0] = held;
            return null;
        });
        ItemStack taken = moving[0];
        if (taken == null) {
            return;
        }
        for (ItemStack left : viewer.getInventory().addItem(taken).values()) {
            putBack(viewer, left);
        }
    }

    private void swapWithHotbar(@NotNull Player viewer, int button) {
        if (button < 0 || button > 8) {
            return;
        }
        PlayerInventory inventory = viewer.getInventory();
        ItemStack swapped = swapWith(copyOf(inventory.getItem(button)));
        if (swapped != MISMATCH) {
            inventory.setItem(button, swapped);
        }
    }

    private void swapWithOffhand(@NotNull Player viewer) {
        PlayerInventory inventory = viewer.getInventory();
        ItemStack swapped = swapWith(copyOf(inventory.getItemInOffHand()));
        if (swapped != MISMATCH) {
            inventory.setItemInOffHand(swapped);
        }
    }

    /// Swaps the slot's item with `incoming`, if `incoming` may go in.
    ///
    /// @return the slot's old item for the player, or [#MISMATCH] if nothing was swapped
    private @Nullable ItemStack swapWith(@Nullable ItemStack incoming) {
        if (incoming != null && (!filter.test(incoming) || incoming.getAmount() > capacity(incoming))) {
            return MISMATCH;
        }
        ItemStack[] out = {null};
        storage.update(index, held -> {
            out[0] = held;
            return incoming;
        });
        return out[0];
    }

    private void drop(@NotNull Player viewer, boolean wholeStack) {
        ItemStack[] dropped = {null};
        storage.update(index, held -> {
            if (held == null) {
                return null;
            }
            int amount = wholeStack ? held.getAmount() : 1;
            dropped[0] = held.asQuantity(amount);
            return amount == held.getAmount() ? null : held.asQuantity(held.getAmount() - amount);
        });
        if (dropped[0] != null) {
            viewer.getWorld().dropItem(viewer.getEyeLocation(), dropped[0],
                    item -> item.setVelocity(viewer.getLocation().getDirection().multiply(0.3)));
        }
    }

    /// A drag across this slot places what the drag would have put here, and takes it off the cursor.
    private void drag(@NotNull InventoryDrag drag) {
        Player viewer = drag.viewer();
        ItemStack placed = drag.placed();
        ItemStack cursor = copyOf(viewer.getItemOnCursor());
        if (placed == null || cursor == null || !cursor.isSimilar(placed) || !filter.test(placed)) {
            return;
        }
        int[] added = {0};
        storage.update(index, held -> {
            if (held != null && !held.isSimilar(placed)) {
                return held;
            }
            int existing = held == null ? 0 : held.getAmount();
            int wanted = Math.min(placed.getAmount(), capacity(placed)) - existing;
            added[0] = Math.clamp(wanted, 0, cursor.getAmount());
            return added[0] == 0 ? held : placed.asQuantity(existing + added[0]);
        });
        if (added[0] > 0) {
            viewer.setItemOnCursor(added[0] == cursor.getAmount() ? null
                    : cursor.asQuantity(cursor.getAmount() - added[0]));
        }
    }

    /// Puts `left` back in this slot, else anywhere in the storage, else drops it at the player's feet.
    private void putBack(@NotNull Player viewer, @NotNull ItemStack left) {
        ItemStack[] rest = {left};
        storage.update(index, held -> {
            if (held == null) {
                rest[0] = null;
                return left;
            }
            return held;
        });
        ItemStack remaining = rest[0] == null ? null : storage.add(rest[0]);
        if (remaining != null) {
            viewer.getWorld().dropItem(viewer.getLocation(), remaining);
        }
    }

    private int capacity(@NotNull ItemStack item) {
        return Math.min(limit, item.getMaxStackSize());
    }

    private static @Nullable ItemStack copyOf(@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? null : item.clone();
    }
}
