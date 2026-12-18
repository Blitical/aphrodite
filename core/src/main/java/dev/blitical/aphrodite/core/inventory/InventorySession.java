package dev.blitical.aphrodite.core.inventory;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import dev.blitical.aphrodite.core.canvas.CanvasSession;
import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.inventory.menu.MenuContext;
import dev.blitical.aphrodite.core.inventory.menu.MenuSupport;
import dev.blitical.aphrodite.core.inventory.menu.MenuSupports;
import dev.blitical.aphrodite.core.packet.PacketFeatures;
import dev.blitical.aphrodite.core.packet.PacketHooks;
import dev.blitical.aphrodite.core.reactive.graph.Tracker;
import dev.blitical.aphrodite.core.render.RenderRecord;
import dev.blitical.aphrodite.core.render.RenderRegistry;
import dev.blitical.aphrodite.event.CloseReason;
import dev.blitical.aphrodite.event.ScreenCloseEvent;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.inventory.ClickArea;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.ItemIds;
import dev.blitical.aphrodite.inventory.menu.MenuControls;
import dev.blitical.aphrodite.inventory.menu.MenuKind;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Reactive;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One viewer's open inventory screen.
///
/// - Everything lives in one root scope in the viewer's domain. Closing the window, logging out or the domain
///   retiring closes that scope.
/// - Each slot has an effect that writes the composited cell into the window. It runs only when the cell's
///   unstamped content changed, and **issues a new item id only then**.
/// - **Closing and reopening wait for the next tick inside the game's inventory events**, where changing the open
///   window is unsafe. Elsewhere they happen right away.
/// - Every method runs on the viewer's own thread, where Paper and Folia deliver inventory events.
final class InventorySession implements MenuContext {

    private static final long RETIRE_WINDOW_TICKS = 100;

    private final @NotNull Player viewer;
    private final @NotNull Scope scope;
    private final @NotNull MenuKind<?> kind;
    private final @NotNull CanvasSession<ItemCell> canvas;
    private final @NotNull RenderRegistry registry;
    private final @NotNull PacketFeatures packets;
    private final @NotNull MenuWindow window;
    private final @Nullable WindowSlot @NotNull [] liveSlots;
    private final @NotNull MutableSignal<Signal<Component>> titleSource;
    private final @NotNull List<MenuHandler<?>> menuHandlers = new ArrayList<>();
    private final @NotNull List<Runnable> slotListeners = new ArrayList<>();
    private final @Nullable MenuControls controls;
    private final int size;
    private @NotNull Component shownTitle;
    private @NotNull Component wantedTitle;
    private int dispatching;
    private boolean opened;
    private boolean closing;
    private boolean closeScheduled;
    private @Nullable CloseReason ownCloseReason;
    private boolean reopenWanted;
    private boolean reopenScheduled;

    private InventorySession(@NotNull Player viewer, @NotNull Scope scope, @NotNull EventInterest interest,
            @NotNull PacketFeatures packets, @NotNull InventoryScreen screen, @NotNull LongSupplier clock) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.packets = Objects.requireNonNull(packets, "packets");
        this.scope = Objects.requireNonNull(scope, "scope");
        this.kind = screen.kind();
        this.size = kind.size();
        this.shownTitle = screen.title();
        this.wantedTitle = shownTitle;
        this.canvas = new CanvasSession<>(scope, viewer, ItemCellTransparency.INSTANCE, interest, kind.columns(),
                kind.rows());
        this.registry = new RenderRegistry(size, clock, RETIRE_WINDOW_TICKS);
        this.titleSource = scope.signal(Signal.constant(shownTitle));

        MenuSupport support = MenuSupports.of(kind);
        this.window = new MenuWindow(viewer, scope, kind, support);
        this.liveSlots = new WindowSlot[size];
        this.controls = support.createControls(this);
    }

    /// Builds the session, runs the setup and opens the window. **Viewer's thread only.**
    ///
    /// If the setup throws, or another plugin cancels the opening, the session's scope is closed.
    static void open(@NotNull Reactive reactive, @NotNull EventInterest interest, @NotNull PacketFeatures packets,
            @NotNull InventoryScreen screen, @NotNull Player viewer, @NotNull LongSupplier clock,
            @NotNull ScreenGuard<InventorySession> guard, @NotNull SessionIndex index) {
        Scope scope = reactive.rootScope(reactive.domain(viewer));
        try {
            InventorySession session = new InventorySession(viewer, scope, interest, packets, screen, clock);
            guard.track(session);
            scope.onCleanup(() -> {
                // While shutting down, the session stays findable until its window really closed.
                if (guard.scopeEnded(session)) {
                    index.remove(session);
                }
            });

            SessionCanvas setupCanvas = new SessionCanvas(session, session.canvas);
            Tracker.runUntracked(() -> screen.setup().accept(setupCanvas));

            // A live title still waiting for a value from another domain opens with the fixed title, then follows.
            scope.effect(session::followTitle);
            session.shownTitle = session.wantedTitle;
            session.window.create(session.shownTitle);
            for (int slot = 0; slot < session.size; slot++) {
                int committedSlot = slot;
                scope.effect(() -> session.commit(committedSlot));
            }

            index.opening(session);
            viewer.openInventory(session.window.current());
            if (!session.window.isShowing()) {
                index.remove(session);
                session.window.clear();
                scope.close();
                return;
            }
            session.opened = true;
            index.put(session);
            if (!session.wantedTitle.equals(session.shownTitle)) {
                session.requestReopen();
            }
        } catch (RuntimeException exception) {
            scope.close();
            throw exception;
        }
    }

    @Override
    public @NotNull Scope scope() {
        return scope;
    }

    @Override
    public @NotNull Signal<Optional<InventoryView>> view() {
        return window.view();
    }

    @Override
    public <E extends Event> void on(@NotNull Class<E> type, @NotNull Consumer<? super E> handler) {
        MenuHandler<E> registered = new MenuHandler<>(Objects.requireNonNull(type, "type"),
                Objects.requireNonNull(handler, "handler"));
        menuHandlers.add(registered);
        scope.onCleanup(() -> menuHandlers.removeIf(listed -> listed == registered));
    }

    @Override
    public void afterSlotChange(@NotNull Runnable action) {
        slotListeners.add(Objects.requireNonNull(action, "action"));
    }

    @Override
    public void useMerchant(@NotNull Merchant merchant) {
        window.useMerchant(merchant);
    }

    @Override
    public void reopen() {
        // Before the window opens there is nothing to reopen: it is built with the current state anyway.
        if (opened) {
            reopenWanted = true;
            requestReopen();
        }
    }

    @Override
    public void restoreResult() {
        if (opened && !isClosed()) {
            window.restoreResult();
        }
    }

    @Override
    public @NotNull Player viewer() {
        return viewer;
    }

    @Override
    public @NotNull PacketHooks packets() {
        return packets.require();
    }

    @NotNull MenuKind<?> kind() {
        return kind;
    }

    @Nullable MenuControls controls() {
        return controls;
    }

    /// Whether `view` is this session's window, including the one replacing it right now.
    boolean owns(@NotNull InventoryView view) {
        return window.owns(view);
    }

    /// Whether the game is in the middle of an event of this window, where changing the open window is unsafe.
    boolean isHandlingEvent() {
        return dispatching > 0;
    }

    /// Marks the start of a Paper event about this window, **before any plugin's listener runs**.
    ///
    /// Until [#exitGameEvent()], closing, reopening and opening other screens wait for the next tick, even when another
    /// plugin's listener asks for them.
    void enterGameEvent() {
        dispatching++;
    }

    /// Marks the end of a Paper event about this window, **after every plugin's listener ran**.
    void exitGameEvent() {
        if (dispatching > 0) {
            dispatching--;
        }
    }

    /// Whether the session is swapping its window, so the close that causes isn't real.
    boolean isReopening() {
        return window.isReopening();
    }

    void title(@NotNull Signal<Component> title) {
        titleSource.set(title);
    }

    void close() {
        if (isClosed() || closing) {
            return;
        }
        if (dispatching > 0 || !opened) {
            if (!closeScheduled) {
                closeScheduled = true;
                scope.domain().executeLater(1, this::closeNow);
            }
            return;
        }
        closeNow();
    }

    void handleClick(@NotNull InventoryClickEvent event) {
        boolean deniedBefore = event.isCancelled();
        event.setCancelled(true);
        if (isClosed()) {
            return;
        }

        int rawSlot = event.getRawSlot();
        int windowSlot = window.windowSlot(event.getView(), rawSlot);
        ClickArea area = rawSlot < 0 ? ClickArea.OUTSIDE : windowSlot >= 0 ? ClickArea.TOP : ClickArea.PLAYER;
        int cell = windowSlot;
        Target target = Target.slot(rawSlot);

        // The current item is read from the server's inventory, so its id is almost always live: a click sent just
        // before the client received a new item still sees the new one. Only retired ids can be detected here.
        long id = area == ClickArea.TOP ? ItemIds.read(event.getCurrentItem()) : ItemIds.NONE;
        long cursorId = ItemIds.read(event.getCursor());
        if (id != ItemIds.NONE) {
            target = Target.item(id);
            RenderRecord record = registry.find(id);
            if (record != null && !record.isRetired()) {
                cell = record.slot();
            }
        }
        boolean stale = isOutdated(id) || isOutdated(cursorId);

        Click click = new Click(viewer, target, rawSlot, area, event.getClick(), event.getAction(),
                event.getHotbarButton(), cursorId, stale);
        int clicked = cell;
        Dispatch dispatch = new Dispatch(click, null, viewer, target, false, liveSlot(cell));
        dispatch(() -> canvas.dispatch(dispatch, clicked));
        event.setCancelled(deniedBefore || click.cancelsVanilla());
    }

    /// Cancels drags that touch the screen. Drags only inside the viewer's own inventory are left alone.
    void handleDrag(@NotNull InventoryDragEvent event) {
        for (int rawSlot : event.getRawSlots()) {
            if (window.windowSlot(event.getView(), rawSlot) >= 0) {
                event.setCancelled(true);
                return;
            }
        }
    }

    /// Tells the screen it is closing, empties the window so it gives nothing back, then closes the scope.
    ///
    /// A session whose scope already ended, like during shutdown, still empties its window.
    void handleClose(@NotNull CloseReason reason) {
        if (isReopening()) {
            return;
        }
        if (closing || isClosed()) {
            window.clear();
            return;
        }
        CloseReason own = ownCloseReason;
        finishClose(own != null && reason == CloseReason.PLUGIN ? own : reason);
    }

    /// Empties and closes the window if the viewer still looks at it, then ends the session. **For shutdown**, where
    /// the close listener may no longer run: a disabled plugin's listeners are skipped.
    void shutDown() {
        if (window.isShowing()) {
            window.clear();
            closeWindow(CloseReason.SHUTDOWN);
        }
        if (!closing && !isClosed()) {
            finishClose(CloseReason.SHUTDOWN);
        }
        window.clear();
    }

    /// Puts the rendered result back after the window computed its own.
    void handlePrepare(@NotNull PrepareResultEvent event) {
        event.setResult(window.renderedResult());
        handleMenuEvent(event);
    }

    /// Puts the rendered result back after a crafting table computed its own.
    void handlePrepare(@NotNull PrepareItemCraftEvent event) {
        event.getInventory().setResult(window.renderedResult());
        handleMenuEvent(event);
    }

    /// Hands a Paper event about this window to the menu controls.
    void handleMenuEvent(@NotNull Event event) {
        if (isClosed()) {
            return;
        }
        dispatch(() -> {
            for (MenuHandler<?> handler : List.copyOf(menuHandlers)) {
                handler.handle(event);
            }
        });
    }

    /// Delivers a resolved event. **An event whose target no longer shows is dropped**, so an outdated item never
    /// reaches whatever replaced it.
    ///
    /// @param target where it is aimed, or null for the whole screen
    /// @param channel the bridge channel it came through, or null when published directly
    /// @param late whether it was handed over from another thread
    void deliver(@NotNull Object event, @Nullable Target target, @Nullable Object channel, boolean late) {
        if (isClosed() || !opened) {
            return;
        }
        if (target == null) {
            Dispatch dispatch = new Dispatch(event, channel, viewer, null, late, null);
            dispatch(() -> canvas.broadcast(dispatch));
            return;
        }

        int cell = resolve(target);
        if (cell >= 0) {
            Dispatch dispatch = new Dispatch(event, channel, viewer, target, late, liveSlot(cell));
            dispatch(() -> canvas.dispatch(dispatch, cell));
        }
    }

    private void finishClose(@NotNull CloseReason reason) {
        closing = true;
        try {
            dispatch(() -> canvas.broadcast(Dispatch.direct(new ScreenCloseEvent(viewer, reason), viewer)));
        } finally {
            try {
                window.clear();
            } finally {
                scope.close();
            }
        }
    }

    // Effects dirtied here run in the domain's next flush, outside the game's event.
    private void dispatch(@NotNull Runnable action) {
        dispatching++;
        try {
            action.run();
        } finally {
            dispatching--;
        }
    }

    private void closeNow() {
        closeScheduled = false;
        if (!isClosed() && !closing && window.isShowing()) {
            closeWindow(CloseReason.SCREEN);
        }
    }

    /// Closes the window, so the close event Paper fires for it carries `reason`.
    private void closeWindow(@NotNull CloseReason reason) {
        ownCloseReason = reason;
        try {
            viewer.closeInventory(InventoryCloseEvent.Reason.PLUGIN);
        } finally {
            ownCloseReason = null;
        }
    }

    private void followTitle() {
        wantedTitle = titleSource.get().get();
        if (opened && !wantedTitle.equals(shownTitle)) {
            requestReopen();
        }
    }

    private void requestReopen() {
        if (!opened || reopenScheduled) {
            return;
        }
        if (dispatching > 0) {
            reopenScheduled = true;
            scope.domain().executeLater(1, this::reopenNow);
        } else {
            reopenNow();
        }
    }

    private void reopenNow() {
        reopenScheduled = false;
        boolean retitled = !wantedTitle.equals(shownTitle);
        if (isClosed() || closing || (!retitled && !reopenWanted) || !window.isShowing()) {
            return;
        }

        reopenWanted = false;
        shownTitle = wantedTitle;
        if (!window.reopen(shownTitle)) {
            // Another plugin refused the new window. Paper already closed the old one, so the screen closes too.
            finishClose(CloseReason.PLUGIN);
        }
    }

    private @Nullable WindowSlot liveSlot(int cell) {
        if (cell < 0 || cell >= size) {
            return null;
        }
        WindowSlot slot = liveSlots[cell];
        if (slot == null) {
            slot = new WindowSlot(window, cell);
            liveSlots[cell] = slot;
        }
        return slot;
    }

    private boolean isOutdated(long id) {
        if (id == ItemIds.NONE) {
            return false;
        }
        RenderRecord record = registry.find(id);
        return record == null || record.isRetired();
    }

    private boolean isClosed() {
        return scope.isClosed();
    }

    private int resolve(@NotNull Target target) {
        return switch (target) {
            case Target.ItemId(long id) -> {
                RenderRecord record = registry.find(id);
                yield record == null ? -1 : record.slot();
            }
            case Target.RawSlot(int slot) -> window.windowSlot(window.current(), slot);
        };
    }

    private void commit(int slot) {
        ItemCell cell = canvas.cell(slot).get();
        ItemCell shown = cell instanceof ItemCell.Filled ? cell : ItemCell.empty();
        if (registry.isCurrent(slot, shown)) {
            return;
        }

        boolean stamped = shown instanceof ItemCell.Filled;
        long id = registry.commit(slot, shown, stamped, canvas.ownerAt(slot));
        window.write(slot, shown instanceof ItemCell.Filled(ItemStack item) ? stamp(item, id) : null);
        for (Runnable listener : List.copyOf(slotListeners)) {
            listener.run();
        }
    }

    /// Stamps `copy`, which [ItemCell.Filled#item()] already made, so no second copy is needed.
    private static @NotNull ItemStack stamp(@NotNull ItemStack copy, long id) {
        copy.editPersistentDataContainer(container -> container.set(ItemIds.KEY, PersistentDataType.LONG, id));
        return copy;
    }

    /// A menu control's handler for one Paper event type.
    private record MenuHandler<E extends Event>(@NotNull Class<E> type, @NotNull Consumer<? super E> handler) {

        void handle(@NotNull Event event) {
            if (type.isInstance(event)) {
                handler.accept(type.cast(event));
            }
        }
    }
}
