package dev.blitical.aphrodite.inventory.storage;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.inventory.InventoryClick;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.click.InventoryDrag;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Iterator;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;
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
/// - The slot's [SlotRule] decides what may go in.
/// - **Clicks Paper or another plugin already refused move nothing**, like those of a protected area.
///
/// ```java
/// furnaceFuel.rule(0, SlotRule.ANY.accepts(item -> item.getType().isFuel()));
/// ui.slot(13, InputSlot.of(furnaceFuel, 0), 1);
/// ```
///
/// @param storage what holds the item
/// @param index   which slot of `storage` this is
public record InputSlot(@NotNull Storage storage, int index) implements Element<ItemCell> {

    /// Told apart by identity: returned when a swap didn't happen, since null means "the slot was empty".
    private static final @NotNull ItemStack MISMATCH = ItemStack.empty();

    /// @throws IndexOutOfBoundsException if `index` is outside `storage`
    public InputSlot {
        Objects.requireNonNull(storage, "storage");
        Objects.checkIndex(index, storage.size());
    }

    /// Slot `index` of `storage`.
    ///
    /// @throws IndexOutOfBoundsException if `index` is outside `storage`
    public static @NotNull InputSlot of(@NotNull Storage storage, int index) {
        return new InputSlot(storage, index);
    }

    @Override
    public @NotNull Signal<ItemCell> render(@NotNull RenderContext context) {
        Signal<Optional<ItemStack>> held = storage.slot(index);
        context.on(InventoryClick.class, click -> {
            if (!click.denied()) {
                click(click);
            }
            return Propagation.CONSUME;
        });
        context.on(InventoryDrag.class, drag -> {
            if (!drag.denied()) {
                drag(drag, context);
            }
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
        SlotRule rule = storage.rule(index);
        boolean accepted = cursor != null && rule.allows(cursor);
        int capacity = cursor == null ? 0 : rule.capacity(cursor);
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
            if (!accepted) {
                return held;
            }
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

    /// Moves the stack into the player's inventory. **What doesn't fit stays in the slot.**
    private void moveToInventory(@NotNull Player viewer) {
        PlayerInventory inventory = viewer.getInventory();
        storage.update(index, held -> {
            if (held == null) {
                return null;
            }
            Iterator<ItemStack> left = inventory.addItem(held).values().iterator();
            return left.hasNext() ? left.next() : null;
        });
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
        SlotRule rule = storage.rule(index);
        if (incoming != null && (!rule.allows(incoming) || incoming.getAmount() > rule.capacity(incoming))) {
            return MISMATCH;
        }
        ItemStack[] out = {null};
        storage.update(index, held -> {
            out[0] = held;
            return incoming;
        });
        return out[0];
    }

    /// Throws items out of the slot. If the world refuses the item, like through another plugin, **it goes back**.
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
        ItemStack thrown = dropped[0];
        if (thrown == null) {
            return;
        }
        Item spawned = viewer.getWorld().dropItem(viewer.getEyeLocation(), thrown,
                item -> item.setVelocity(viewer.getLocation().getDirection().multiply(0.3)));
        if (!spawned.isValid()) {
            giveBack(viewer, thrown);
        }
    }

    /// A drag across this slot moves what the drag would have added here **once the drag is over**: Paper puts the
    /// cursor back after a cancelled drag, so taking items off it now would be undone.
    ///
    /// - The client only drags onto empty slots here, since shown items carry an id the cursor item lacks.
    /// - Nothing moves if the viewer left the window or no longer holds the item by then.
    private void drag(@NotNull InventoryDrag drag, @NotNull Scope scope) {
        ItemStack placed = drag.placed();
        ItemStack before = drag.cursor();
        if (placed == null || before == null || !before.isSimilar(placed) || !storage.rule(index).allows(placed)) {
            return;
        }
        ItemStack shown = storage.get(index);
        if (shown != null && !shown.isSimilar(placed)) {
            return;
        }
        int requested = placed.getAmount() - (shown == null ? 0 : shown.getAmount());
        if (requested <= 0) {
            return;
        }
        Player viewer = drag.viewer();
        InventoryView view = viewer.getOpenInventory();
        scope.timeout(1, () -> depositDragged(viewer, view, placed, requested));
    }

    private void depositDragged(@NotNull Player viewer, @NotNull InventoryView view, @NotNull ItemStack placed,
            int requested) {
        ItemStack cursor = copyOf(viewer.getItemOnCursor());
        if (!viewer.isOnline() || viewer.getOpenInventory() != view || cursor == null || !cursor.isSimilar(placed)) {
            return;
        }
        int capacity = storage.rule(index).capacity(placed);
        int[] added = {0};
        storage.update(index, held -> {
            if (held != null && !held.isSimilar(placed)) {
                return held;
            }
            int existing = held == null ? 0 : held.getAmount();
            added[0] = Math.clamp(Math.min(requested, capacity - existing), 0, cursor.getAmount());
            return added[0] == 0 ? held : placed.asQuantity(existing + added[0]);
        });
        if (added[0] > 0) {
            viewer.setItemOnCursor(added[0] == cursor.getAmount() ? null
                    : cursor.asQuantity(cursor.getAmount() - added[0]));
        }
    }

    /// Puts `item` back in this slot, else anywhere in the storage, else in the player's inventory, and only drops
    /// what is still left.
    private void giveBack(@NotNull Player viewer, @NotNull ItemStack item) {
        boolean[] restored = {false};
        storage.update(index, held -> {
            if (held == null) {
                restored[0] = true;
                return item;
            }
            return held;
        });
        if (restored[0]) {
            return;
        }
        ItemStack left = storage.add(item);
        if (left != null) {
            viewer.getInventory().addItem(left).values()
                    .forEach(rest -> viewer.getWorld().dropItem(viewer.getLocation(), rest));
        }
    }

    private static @Nullable ItemStack copyOf(@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? null : item.clone();
    }
}
