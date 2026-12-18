package dev.blitical.aphrodite.core.inventory.window;

import dev.blitical.aphrodite.core.packet.PacketHooks;
import dev.blitical.aphrodite.inventory.display.GhostRecipe;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// What a screen does better **when PacketEvents happens to be there**. Without it, every method here does nothing
/// and the screen falls back to what Paper alone can do. Owning thread only, unless noted.
///
/// - Each window the screen opens gets its own [PacketHooks.Window], staged right before opening, so nothing meant
///   for it lands on another window.
/// - Titles change **without reopening the window**, so the cursor stays put.
/// - Clicks made before the client got the latest slots count as
///   [stale](dev.blitical.aphrodite.inventory.InventoryClick#stale()).
/// - A locked screen **never closes on the client**: closing is undone before the server hears of it.
/// - Menus with state only the client keeps, like trade offers or a typed anvil name, are always reopened instead.
public final class SessionPackets {

    private static final @NotNull Set<InventoryType> NOT_REPLAYABLE = Set.of(InventoryType.MERCHANT,
            InventoryType.ANVIL, InventoryType.LECTERN);

    private final @NotNull Player viewer;
    private final @Nullable PacketHooks hooks;
    private volatile boolean locked;
    private @Nullable PacketHooks.Window window;
    private @Nullable PacketHooks.Window overlaid;
    private @Nullable LowerInventory lower;
    private @Nullable GhostRecipe ghost;
    private boolean drewOver;

    public SessionPackets(@NotNull Player viewer, @Nullable PacketHooks hooks) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.hooks = hooks;
    }

    /// Whether the click on `rawSlot` was made on an outdated view. Call it once for every click, in order.
    public boolean clickedStale(int rawSlot) {
        PacketHooks.Window current = window;
        return hooks != null && current != null && hooks.clickedStale(viewer, current.containerId(), rawSlot);
    }

    /// Whether the player may close the screen right now. **Any thread** reads it.
    public void locked(boolean lockedNow) {
        locked = lockedNow;
    }

    /// Prepares packet work for `view`, which opens right after. `held` runs **on a network thread** with the window
    /// each time closing it was undone.
    public void opening(@NotNull InventoryView view, @NotNull Consumer<PacketHooks.Window> held) {
        Objects.requireNonNull(held, "held");
        if (hooks == null) {
            return;
        }
        closeWindow();
        PacketHooks.Window next = hooks.expectWindow(viewer);
        window = next;
        if (isReplayable(view)) {
            next.holdClose(() -> locked, () -> held.accept(next));
        }
        LowerInventory drawn = lower;
        if (drawn != null) {
            drawOver(next, drawn, view);
        }
        GhostRecipe recipe = ghost;
        if (recipe != null) {
            showGhost(next, recipe);
        }
    }

    /// Whether `held` is still this screen's window.
    public boolean isCurrent(@NotNull PacketHooks.Window held) {
        return held == window;
    }

    /// The window went away, or another screen's window replaces it. The player sees their real items again.
    public void hidden() {
        closeWindow();
        LowerInventory drawn = lower;
        if (drawn != null) {
            drawn.detach();
        }
        if (drewOver && hooks != null) {
            drewOver = false;
            hooks.restoreInventory(viewer);
        }
    }

    /// Shows `title` on the open window `view` and sends its items again.
    ///
    /// @return `false` if the window must be reopened instead
    public boolean retitle(@NotNull InventoryView view, @NotNull Component title) {
        PacketHooks.Window current = window;
        if (current == null || !isReplayable(view)) {
            return false;
        }
        current.title(GlobalTranslator.render(title, viewer.locale()));
        viewer.updateInventory();
        return true;
    }

    /// Starts drawing `created` over the lower inventory, right away if `showing` is the open window.
    public void lower(@NotNull LowerInventory created, @Nullable InventoryView showing) {
        lower = Objects.requireNonNull(created, "created");
        PacketHooks.Window current = window;
        if (current != null && showing != null) {
            drawOver(current, created, showing);
        }
    }

    /// Shows a changed lower inventory cell.
    public void showLower(int cell, @Nullable ItemStack item) {
        PacketHooks.Window current = overlaid;
        if (current != null && current == window) {
            current.showOverlay(cell, item);
        }
    }

    /// Shows `recipe` as a ghost in the window's crafting grid, now and whenever the window opens again.
    public void ghost(@NotNull GhostRecipe recipe) {
        ghost = Objects.requireNonNull(recipe, "recipe");
        PacketHooks.Window current = window;
        if (current != null) {
            showGhost(current, recipe);
        }
    }

    private void drawOver(@NotNull PacketHooks.Window target, @NotNull LowerInventory drawn,
            @NotNull InventoryView view) {
        int[] rawSlots = drawn.attach(view);
        if (rawSlots == null) {
            return;
        }
        target.overlay(rawSlots);
        for (int cell = 0; cell < rawSlots.length; cell++) {
            target.showOverlay(cell, drawn.drawn(cell));
        }
        overlaid = target;
        drewOver = true;
    }

    private void closeWindow() {
        PacketHooks.Window current = window;
        window = null;
        overlaid = null;
        if (current != null) {
            current.close();
        }
    }

    private static void showGhost(@NotNull PacketHooks.Window target, @NotNull GhostRecipe recipe) {
        target.ghostRecipe(recipe.width(), recipe.height(), recipe.ingredients(), recipe.result());
    }

    private static boolean isReplayable(@NotNull InventoryView view) {
        return !NOT_REPLAYABLE.contains(view.getType());
    }
}
