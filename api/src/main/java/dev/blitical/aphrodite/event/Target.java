package dev.blitical.aphrodite.event;

import org.jetbrains.annotations.NotNull;

/// Where a [TargetedEvent] is aimed.
///
/// - [ItemId]: a rendered item, found by the id Aphrodite stamps on it. **Prefer this** when you have the item,
///   because it still finds the right element after the item moved.
/// - [RawSlot]: a raw slot number of the open view, like
///   [org.bukkit.event.inventory.InventoryClickEvent#getRawSlot()].
public sealed interface Target permits Target.ItemId, Target.RawSlot {

    static @NotNull Target item(long id) {
        return new ItemId(id);
    }

    static @NotNull Target slot(int rawSlot) {
        return new RawSlot(rawSlot);
    }

    record ItemId(long id) implements Target {
    }

    record RawSlot(int slot) implements Target {
    }
}
