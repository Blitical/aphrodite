package dev.blitical.aphrodite.core.inventory;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Finds the session behind a window. **Each viewer has at most one open session**: the one opened last.
///
/// Windows built from Paper's menu types have no holder of their own, so events are matched by viewer and window.
final class SessionIndex {

    private final @NotNull Map<UUID, InventorySession> sessions = new ConcurrentHashMap<>();

    void put(@NotNull InventorySession session) {
        sessions.put(session.viewer().getUniqueId(), session);
    }

    void remove(@NotNull InventorySession session) {
        sessions.remove(session.viewer().getUniqueId(), session);
    }

    /// The session showing `view` to `viewer`, or null if that window isn't a screen.
    @Nullable InventorySession find(@NotNull HumanEntity viewer, @NotNull InventoryView view) {
        Objects.requireNonNull(view, "view");
        InventorySession session = sessions.get(viewer.getUniqueId());
        return session != null && session.owns(view) ? session : null;
    }

    /// The session opened last for `viewer`, or null, without checking which window they look at. **Any thread.**
    @Nullable InventorySession latest(@NotNull HumanEntity viewer) {
        return sessions.get(viewer.getUniqueId());
    }

    /// The session behind the window `viewer` has open, or null.
    @Nullable InventorySession find(@NotNull HumanEntity viewer) {
        return find(viewer, viewer.getOpenInventory());
    }
}
