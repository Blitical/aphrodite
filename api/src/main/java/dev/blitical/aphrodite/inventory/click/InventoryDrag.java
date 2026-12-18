package dev.blitical.aphrodite.inventory.click;

import dev.blitical.aphrodite.event.TargetedEvent;
import java.util.Set;
import org.bukkit.event.inventory.DragType;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A drag of the cursor item **across a screen's slots**, routed to **each element it touches**, one event per slot.
///
/// - Drags only inside the player's own inventory don't reach the screen.
/// - **Vanilla never moves items into the screen.** The drag stays cancelled, so the cursor keeps its items.
///
/// ```java
/// Item.of(trash).with(Modifier.on(InventoryDrag.class, drag -> {
///     drag.viewer().sendActionBar(Component.text("Click to throw items away instead"));
///     return Propagation.CONSUME;
/// }));
/// ```
public interface InventoryDrag extends TargetedEvent {

    /// The raw slot of the view this event is about.
    int rawSlot();

    /// Every raw slot of the view the drag touches, the player's own inventory included.
    @NotNull Set<Integer> rawSlots();

    /// Whether the items are **spread evenly** or one is placed per slot.
    @NotNull DragType type();

    /// A copy of the item the drag would have placed in this slot, or `null` if none.
    @Nullable ItemStack placed();

    /// A copy of the item on the cursor before the drag, or `null` if none.
    @Nullable ItemStack cursor();

    /// Whether **Paper or another plugin refused this drag** before Aphrodite saw it. Elements that move real items
    /// do nothing then.
    boolean denied();
}
