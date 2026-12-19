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
/// - A use only reaches the element the player saw: if the slot changed before the use arrived, it is dropped.
/// - Closing inside one of its own handlers waits until the outermost handler finished.
/// - Owning thread only, unless noted.
final class HotbarSession {

    /// Stamped on every drawn item under [ItemIds#KEY], so a copy of one never counts as a real item.
    static final long DRAWN_MARK = -1;

    private final @NotNull Player viewer;
    private final @NotNull Scope scope;
    private final @NotNull PaperHotbars hotbars;
    private final @NotNull PacketHooks hooks;
    private final @NotNull PacketHooks.Hotbar drawn;
    private final @NotNull CanvasSession<ItemCell> canvas;
    private final @NotNull MutableSignal<Integer> held;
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
        // Paused from the start, so nothing drawn can leak into a window that is already open.
        this.paused = hasWindowOpen();
        this.drawn = hooks.drawHotbar(viewer, new Input(scope.domain()), paused);
    }

    /// Runs `screen`'s setup for `viewer` and starts drawing.
    ///
    /// @return the session, which is already closed if the setup closed it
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
            if (session.closed) {
                return session;
            }
            for (int slot = 0; slot < HotbarCanvas.SLOTS; slot++) {
                int drawnSlot = slot;
                scope.effect(() -> session.draw(drawnSlot));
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

    boolean isClosed() {
        return closed;
    }

    void use(int slot, int generation, @NotNull HotbarAction action) {
        if (action == HotbarAction.SWAP_HANDS && viewer.isOnline()) {
            // The client may have swapped the drawn item into its off hand, which only the server can put back.
            viewer.updateInventory();
        }
        if (!isActive() || !drawn.isCurrent(slot, generation)) {
            return;
        }

        dispatching++;
        try {
            canvas.dispatch(Dispatch.direct(new HotbarUse(viewer, slot, action), viewer), slot);
        } finally {
            dispatching--;
            CloseReason reason = pendingClose;
            if (dispatching == 0 && reason != null) {
                pendingClose = null;
                close(reason);
            }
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

    /// Stops drawing and forgets this session **without touching the world**, for when the viewer's thread can't be
    /// reached. Its scope goes with the viewer's domain. Any thread.
    void abandon() {
        closed = true;
        drawn.close();
        hotbars.forget(this);
    }

    private void end() {
        closed = true;
        drawn.close();
        if (viewer.isOnline()) {
            hooks.restoreHotbar(viewer);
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

    /// Tells this session what the player does, on its own thread.
    private final class Input implements PacketHooks.HotbarInput {

        private final @NotNull Domain domain;

        private Input(@NotNull Domain domain) {
            this.domain = Objects.requireNonNull(domain, "domain");
        }

        @Override
        public void used(int slot, int generation, @NotNull HotbarAction action) {
            domain.execute(() -> use(slot, generation, action));
        }

        @Override
        public void held(int slot) {
            domain.execute(() -> {
                if (!closed) {
                    held.set(slot);
                }
            });
        }
    }

    /// Marks `copy`, which [ItemCell.Filled#item()] already made.
    private static @NotNull ItemStack mark(@NotNull ItemStack copy) {
        copy.editPersistentDataContainer(container -> container.set(ItemIds.KEY, PersistentDataType.LONG,
                DRAWN_MARK));
        return copy;
    }
}
