package dev.blitical.aphrodite.inventory;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Reads the **id Aphrodite stamps on every item it shows**.
///
/// - Every shown item carries one, stored as a `long` under [#KEY].
/// - The id changes whenever the item's content changes, so an old copy of an item can be told apart from the current
///   one.
/// - Use it to aim your own [dev.blitical.aphrodite.event.TargetedEvent]s with
///   [dev.blitical.aphrodite.event.Target#item(long)].
public final class ItemIds {

    /// Means "no id". Real ids are never 0.
    public static final long NONE = 0;

    public static final @NotNull NamespacedKey KEY = new NamespacedKey("aphrodite", "id");

    private ItemIds() {
    }

    /// The id on `item`, or [#NONE] if it has none.
    public static long read(@Nullable ItemStack item) {
        if (item == null || item.isEmpty()) {
            return NONE;
        }
        Long id = item.getPersistentDataContainer().get(KEY, PersistentDataType.LONG);
        return id == null ? NONE : id;
    }
}
