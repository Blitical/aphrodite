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
/// - Windows built from Paper's menu types have no holder of their own, so events are matched by viewer and window.
/// - **A session being opened is findable by its own window**, so the open event reaches it, while the window it
///   replaces still finds the old session and closes it.
final class SessionIndex {

    private final @NotNull Map<UUID, InventorySession> sessions = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, InventorySession> opening = new ConcurrentHashMap<>();

    void opening(@NotNull InventorySession session) {
        opening.put(session.viewer().getUniqueId(), session);
    }

    void put(@NotNull InventorySession session) {
        UUID id = session.viewer().getUniqueId();
        sessions.put(id, session);
        opening.remove(id, session);
    }

    void remove(@NotNull InventorySession session) {
        UUID id = session.viewer().getUniqueId();
        sessions.remove(id, session);
        opening.remove(id, session);
    }

    /// The session showing `view` to `viewer`, or null if that window isn't a screen.
    @Nullable InventorySession find(@NotNull HumanEntity viewer, @NotNull InventoryView view) {
        Objects.requireNonNull(view, "view");
        UUID id = viewer.getUniqueId();
        InventorySession session = sessions.get(id);
        if (session != null && session.owns(view)) {
            return session;
        }
        InventorySession opened = opening.get(id);
        return opened != null && opened.owns(view) ? opened : null;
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
