package dev.blitical.aphrodite.core.inventory.window;

import dev.blitical.aphrodite.core.packet.PacketHooks;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// What a screen does better **when PacketEvents happens to be there**. Without it, every method here does nothing
/// and the screen falls back to what Paper alone can do. Owning thread only, unless noted.
///
/// - Titles change **without reopening the window**, so the cursor stays put.
/// - Clicks made before the client got the latest slots count as
///   [stale](dev.blitical.aphrodite.inventory.InventoryClick#stale()).
/// - A locked screen **never closes on the client**: closing is undone before the server hears of it.
public final class SessionPackets {

    private final @NotNull Player viewer;
    private final @Nullable PacketHooks hooks;
    private volatile boolean locked;
    private @Nullable PacketHooks.Hook hold;

    public SessionPackets(@NotNull Player viewer, @Nullable PacketHooks hooks) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.hooks = hooks;
    }

    public @Nullable PacketHooks hooks() {
        return hooks;
    }

    /// Whether the click on `rawSlot` was made on an outdated view. Call it once for every click, in order.
    public boolean clickedStale(int rawSlot) {
        return hooks != null && hooks.clickedStale(viewer, rawSlot);
    }

    /// Shows `title` on the open window `view` and sends its items again.
    ///
    /// @return `false` if the window must be reopened instead, like a trade window, whose offers would be lost
    public boolean retitle(@NotNull InventoryView view, @NotNull Component title) {
        if (hooks == null || view.getType() == InventoryType.MERCHANT
                || !hooks.retitle(viewer, GlobalTranslator.render(title, viewer.locale()))) {
            return false;
        }
        viewer.updateInventory();
        return true;
    }

    /// Whether the player may close the screen right now. **Any thread** reads it.
    public void locked(boolean lockedNow) {
        locked = lockedNow;
    }

    /// Starts holding the newly shown window open while [#locked(boolean)]. `held` runs **on a network thread** each
    /// time closing was undone.
    public void shown(@NotNull Runnable held) {
        Objects.requireNonNull(held, "held");
        if (hooks != null && hold == null) {
            hold = hooks.holdClose(viewer, () -> locked, held);
        }
    }

    /// Stops holding, because the window went away or belongs to another screen now.
    public void hidden() {
        PacketHooks.Hook started = hold;
        hold = null;
        if (started != null) {
            started.close();
        }
    }
}
