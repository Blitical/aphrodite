package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.inventory.ClickArea;
import dev.blitical.aphrodite.inventory.InventoryClick;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.jetbrains.annotations.NotNull;

/// An [InventoryClick], built from a Bukkit click before routing.
///
/// [#cancelsVanilla()] is read **after** routing to decide whether the Bukkit event stays cancelled.
final class Click implements InventoryClick {

    private final @NotNull Player viewer;
    private final @NotNull Target target;
    private final int rawSlot;
    private final @NotNull ClickArea area;
    private final @NotNull ClickType type;
    private final @NotNull InventoryAction action;
    private final int hotbarButton;
    private final long cursorItemId;
    private final boolean stale;
    private final boolean denied;
    private boolean vanillaAllowed;

    Click(@NotNull Player viewer, @NotNull Target target, int rawSlot, @NotNull ClickArea area,
            @NotNull ClickType type, @NotNull InventoryAction action, int hotbarButton, long cursorItemId,
            boolean stale, boolean denied) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.target = Objects.requireNonNull(target, "target");
        this.area = Objects.requireNonNull(area, "area");
        this.type = Objects.requireNonNull(type, "type");
        this.action = Objects.requireNonNull(action, "action");
        this.rawSlot = rawSlot;
        this.hotbarButton = hotbarButton;
        this.cursorItemId = cursorItemId;
        this.stale = stale;
        this.denied = denied;
    }

    @Override
    public @NotNull Player viewer() {
        return viewer;
    }

    @Override
    public @NotNull Target target() {
        return target;
    }

    @Override
    public int rawSlot() {
        return rawSlot;
    }

    @Override
    public @NotNull ClickArea area() {
        return area;
    }

    @Override
    public @NotNull ClickType type() {
        return type;
    }

    @Override
    public @NotNull InventoryAction action() {
        return action;
    }

    @Override
    public int hotbarButton() {
        return hotbarButton;
    }

    @Override
    public long cursorItemId() {
        return cursorItemId;
    }

    @Override
    public boolean stale() {
        return stale;
    }

    @Override
    public boolean denied() {
        return denied;
    }

    @Override
    public void allowVanilla() {
        vanillaAllowed = true;
    }

    @Override
    public boolean isVanillaAllowed() {
        return vanillaAllowed;
    }

    /// Whether the Bukkit event must stay cancelled.
    ///
    /// **Only clicks inside the player's own inventory can be allowed.** Everything that touches the screen stays
    /// cancelled, because a rendered item that left the screen would come back on the next render or title change:
    ///
    /// - every click on the screen's own slots, including number-key and offhand swaps;
    /// - shift-clicking from below, which moves items into the screen;
    /// - double-click collecting, which takes matching items out of it.
    boolean cancelsVanilla() {
        if (!vanillaAllowed || area == ClickArea.TOP) {
            return true;
        }
        return action == InventoryAction.COLLECT_TO_CURSOR || action == InventoryAction.MOVE_TO_OTHER_INVENTORY;
    }
}
