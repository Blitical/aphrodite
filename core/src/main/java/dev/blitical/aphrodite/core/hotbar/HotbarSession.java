package dev.blitical.aphrodite.core.hotbar;

import dev.blitical.aphrodite.core.canvas.CanvasSession;
import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.inventory.ItemCellTransparency;
import dev.blitical.aphrodite.core.packet.PacketHooks;
import dev.blitical.aphrodite.core.reactive.graph.Tracker;
import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import dev.blitical.aphrodite.event.lifecycle.ScreenCloseEvent;
import dev.blitical.aphrodite.hotbar.HotbarAction;
import dev.blitical.aphrodite.hotbar.HotbarCanvas;
import dev.blitical.aphrodite.hotbar.HotbarScreen;
import dev.blitical.aphrodite.hotbar.HotbarUse;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.ItemIds;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One viewer's open [HotbarScreen]: a 9 × 1 canvas, **drawn over their real hotbar through packets**.
///
/// - Paused while a window is open, since windows show the real items anyway.
/// - One press can reach the server twice, like a right-click on a block, so a repeat of the same action within a
///   tick is dropped.
/// - Closing inside one of its own handlers waits until the handler finished.
/// - Owning thread only, unless noted.
final class HotbarSession {

    /// Stamped on every drawn item under [ItemIds#KEY], so a copy of one never counts as a real item.
    static final long DRAWN_MARK = -1;

    private static final long REPEAT_NANOS = 50_000_000L;

    private final @NotNull Player viewer;
    private final @NotNull Scope scope;
    private final @NotNull PaperHotbars hotbars;
    private final @NotNull PacketHooks hooks;
    private final @NotNull PacketHooks.Hotbar drawn;
    private final @NotNull CanvasSession<ItemCell> canvas;
    private final @NotNull MutableSignal<Integer> held;
    private final long @NotNull [] lastUse = new long[HotbarAction.values().length];
    private boolean paused;
    private boolean closed;
    private int dispatching;
    private @Nullable CloseReason pendingClose;

    private HotbarSession(@NotNull Player viewer, @NotNull Scope scope, @NotNull PaperHotbars hotbars,
            @NotNull PacketHooks hooks) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.scope = Objects.requireNonNull(scope, "scope");
        this.hotbars = Objects.requireNonNull(hotbars, "hotbars");
        this.hooks = Objects.requireNonNull(hooks, "hooks");
        this.canvas = new CanvasSession<>(scope, viewer, ItemCellTransparency.INSTANCE, EventInterest.NONE,
                HotbarCanvas.SLOTS, 1);
        this.held = scope.signal(viewer.getInventory().getHeldItemSlot());
        Domain domain = scope.domain();
        this.drawn = hooks.drawHotbar(viewer, (slot, action) -> domain.execute(() -> use(slot, action)));
    }

    /// Runs `screen`'s setup for `viewer` and starts drawing.
    ///
    /// @throws RuntimeException whatever the setup threw, after giving the real hotbar back
    static @NotNull HotbarSession open(@NotNull PaperHotbars hotbars, @NotNull Scope scope,
            @NotNull PacketHooks hooks, @NotNull HotbarScreen screen, @NotNull Player viewer) {
        HotbarSession session;
        try {
            session = new HotbarSession(viewer, scope, hotbars, hooks);
        } catch (RuntimeException exception) {
            scope.close();
            throw exception;
        }

        try {
            SessionHotbarCanvas setupCanvas = new SessionHotbarCanvas(session, session.canvas.canvas());
            Tracker.runUntracked(() -> screen.setup().accept(setupCanvas));
            for (int slot = 0; slot < HotbarCanvas.SLOTS; slot++) {
                int drawnSlot = slot;
                scope.effect(() -> session.draw(drawnSlot));
            }
            if (session.hasWindowOpen()) {
                session.pause();
            }
        } catch (RuntimeException exception) {
            session.end();
            throw exception;
        }
        return session;
    }

    @NotNull Player viewer() {
        return viewer;
    }

    @NotNull MutableSignal<Integer> held() {
        return held;
    }

    /// Whether uses and the locked hotbar apply right now: open, and no window in the way.
    boolean isActive() {
        return !closed && !paused;
    }

    boolean isDispatching() {
        return dispatching > 0;
    }

    void use(int slot, @NotNull HotbarAction action) {
        if (!isActive()) {
            return;
        }
        long now = System.nanoTime();
        if (now - lastUse[action.ordinal()] < REPEAT_NANOS) {
            return;
        }
        lastUse[action.ordinal()] = now;

        dispatching++;
        try {
            canvas.dispatch(Dispatch.direct(new HotbarUse(viewer, slot, action), viewer), slot);
        } finally {
            dispatching--;
        }
        if (pendingClose != null) {
            close(pendingClose);
        } else if (action == HotbarAction.DROP || action == HotbarAction.SWAP_HANDS) {
            // The client already moved the drawn item, and the server had nothing to undo it with.
            viewer.updateInventory();
        }
    }

    void pause() {
        if (!closed && !paused) {
            paused = true;
            drawn.pause();
        }
    }

    /// Draws again a tick after a window closed, once the window's own clean-up went out, unless another opened.
    void resumeSoon() {
        if (closed || !paused) {
            return;
        }
        scope.domain().executeLater(1, () -> {
            if (!closed && paused && !hasWindowOpen()) {
                paused = false;
                drawn.resume();
            }
        });
    }

    void close(@NotNull CloseReason reason) {
        if (closed) {
            return;
        }
        if (dispatching > 0) {
            pendingClose = reason;
            return;
        }
        closed = true;
        try {
            canvas.broadcast(Dispatch.direct(new ScreenCloseEvent(viewer, reason), viewer));
        } catch (RuntimeException exception) {
            scope.domain().report(exception);
        }
        end();
    }

    /// Stops drawing **without touching the world**, for when the viewer's thread can't be reached. Any thread.
    void abandon() {
        drawn.close();
    }

    private void end() {
        closed = true;
        drawn.close();
        if (viewer.isOnline()) {
            hooks.restoreInventory(viewer);
        }
        scope.close();
        hotbars.forget(this);
    }

    private void draw(int slot) {
        ItemCell cell = canvas.cell(slot).get();
        drawn.show(slot, cell instanceof ItemCell.Filled(ItemStack item) ? mark(item) : null);
    }

    private boolean hasWindowOpen() {
        InventoryType open = viewer.getOpenInventory().getType();
        return open != InventoryType.CRAFTING && open != InventoryType.CREATIVE;
    }

    /// Marks `copy`, which [ItemCell.Filled#item()] already made.
    private static @NotNull ItemStack mark(@NotNull ItemStack copy) {
        copy.editPersistentDataContainer(container -> container.set(ItemIds.KEY, PersistentDataType.LONG,
                DRAWN_MARK));
        return copy;
    }
}
