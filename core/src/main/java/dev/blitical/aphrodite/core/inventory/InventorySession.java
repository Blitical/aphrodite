package dev.blitical.aphrodite.core.inventory;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import dev.blitical.aphrodite.core.canvas.CanvasSession;
import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.core.inventory.flow.CloseLock;
import dev.blitical.aphrodite.core.inventory.menu.MenuContext;
import dev.blitical.aphrodite.core.inventory.menu.MenuSupport;
import dev.blitical.aphrodite.core.inventory.menu.MenuSupports;
import dev.blitical.aphrodite.core.packet.PacketFeatures;
import dev.blitical.aphrodite.core.packet.PacketHooks;
import dev.blitical.aphrodite.core.reactive.ReactiveScope;
import dev.blitical.aphrodite.core.reactive.graph.PauseGate;
import dev.blitical.aphrodite.core.reactive.graph.Tracker;
import dev.blitical.aphrodite.core.render.RenderRecord;
import dev.blitical.aphrodite.core.render.RenderRegistry;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import dev.blitical.aphrodite.event.lifecycle.ScreenCloseBlockedEvent;
import dev.blitical.aphrodite.event.lifecycle.ScreenCloseEvent;
import dev.blitical.aphrodite.event.lifecycle.ScreenPauseEvent;
import dev.blitical.aphrodite.event.lifecycle.ScreenResumeEvent;
import dev.blitical.aphrodite.inventory.ClickArea;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.ItemIds;
import dev.blitical.aphrodite.inventory.flow.ScreenNavigator;
import dev.blitical.aphrodite.inventory.flow.ScreenOptions;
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
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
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
/// - **A pushed screen pauses the one below**: its window closes, but its scope lives on until the player comes back
///   or the stack ends. See [SessionNavigator].
/// - **A locked screen opens again** on the next tick when the player closes it. See [CloseLock].
final class InventorySession implements MenuContext {

    private static final long RETIRE_WINDOW_TICKS = 100;

    private final @NotNull Player viewer;
    private final @NotNull SessionEnvironment environment;
    private final @NotNull Scope scope;
    private final @Nullable PauseGate gate;
    private final @Nullable InventorySession parent;
    private final @Nullable Consumer<Object> resultSink;
    private final int depth;
    private final @NotNull ScreenOptions options;
    private final @NotNull CloseLock lock;
    private final @NotNull SessionNavigator navigator;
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
    private boolean pausing;
    private boolean paused;
    private boolean relocking;
    private boolean handingOff;

    private InventorySession(@NotNull Player viewer, @NotNull Scope scope, @NotNull SessionEnvironment environment,
            @NotNull InventoryScreen screen, @Nullable InventorySession parent, @Nullable Consumer<Object> resultSink) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.environment = Objects.requireNonNull(environment, "environment");
        this.packets = environment.packets();
        this.scope = Objects.requireNonNull(scope, "scope");
        this.gate = scope instanceof ReactiveScope reactiveScope ? reactiveScope.gate() : null;
        this.parent = parent;
        this.resultSink = resultSink;
        this.depth = parent == null ? 0 : parent.depth + 1;
        this.options = screen.options();
        this.lock = new CloseLock(scope, options, environment.clock());
        this.navigator = new SessionNavigator(this);
        this.kind = screen.kind();
        this.size = kind.size();
        this.shownTitle = screen.title();
        this.wantedTitle = shownTitle;
        this.canvas = new CanvasSession<>(scope, viewer, ItemCellTransparency.INSTANCE, environment.interest(),
                kind.columns(), kind.rows());
        this.registry = new RenderRegistry(size, environment.clock(), RETIRE_WINDOW_TICKS);
        this.titleSource = scope.signal(Signal.constant(shownTitle));

        MenuSupport support = MenuSupports.of(kind);
        this.window = new MenuWindow(viewer, scope, kind, support);
        this.liveSlots = new WindowSlot[size];
        this.controls = support.createControls(this);
        scope.provide(ScreenNavigator.KEY, navigator);
    }

    /// Builds the session, runs the setup and opens the window. **Viewer's thread only.**
    ///
    /// - If the setup throws, or another plugin cancels the opening, the session's scope is closed.
    /// - With a `parent`, the parent's window closing for this one **pauses** the parent instead of closing it.
    ///
    /// @param resultSink takes what this screen [finishes](SessionNavigator#finish(Object)) with, or null
    /// @return whether the window opened
    static boolean open(@NotNull SessionEnvironment environment, @NotNull InventoryScreen screen,
            @NotNull Player viewer, @Nullable InventorySession parent, @Nullable Consumer<Object> resultSink) {
        Reactive reactive = environment.reactive();
        ScreenGuard<InventorySession> guard = environment.guard();
        SessionIndex index = environment.index();
        Scope scope = reactive.rootScope(reactive.domain(viewer));
        try {
            InventorySession session = new InventorySession(viewer, scope, environment, screen, parent, resultSink);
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
            if (parent != null) {
                parent.pausing = true;
            }
            try {
                viewer.openInventory(session.window.current());
            } finally {
                if (parent != null) {
                    parent.pausing = false;
                }
            }
            if (!session.window.isShowing()) {
                index.remove(session);
                session.window.clear();
                scope.close();
                return false;
            }
            session.opened = true;
            index.put(session);
            if (!session.wantedTitle.equals(session.shownTitle)) {
                session.requestReopen();
            }
            return true;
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

    @NotNull SessionEnvironment environment() {
        return environment;
    }

    @NotNull SessionNavigator navigator() {
        return navigator;
    }

    @Nullable InventorySession parent() {
        return parent;
    }

    @Nullable Consumer<Object> resultSink() {
        return resultSink;
    }

    int depth() {
        return depth;
    }

    boolean isClosed() {
        return scope.isClosed() || closing;
    }

    void closable(@NotNull Signal<Boolean> closable) {
        lock.closable(closable);
    }

    void closeWhen(@NotNull Signal<Boolean> condition) {
        Objects.requireNonNull(condition, "condition");
        scope.effect(() -> {
            if (condition.get()) {
                scope.untracked(this::close);
            }
        });
    }

    /// Runs `action` now, or on the next tick inside an event of this window, where changing windows is unsafe.
    void whenSafe(@NotNull Runnable action) {
        if (dispatching > 0 || !opened) {
            scope.domain().executeLater(1, () -> {
                if (!isClosed()) {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    /// Runs `action`, during which this screen's window closing counts as [CloseReason#SCREEN] and **leaves the
    /// screens below alone**, because navigation moves on from it.
    void handOff(@NotNull Runnable action) {
        handingOff = true;
        ownCloseReason = CloseReason.SCREEN;
        try {
            action.run();
        } finally {
            handingOff = false;
            ownCloseReason = null;
        }
    }

    /// Brings this paused screen back over whatever the viewer looks at, with the same items and state.
    ///
    /// @return whether it shows again. If another plugin refused it, it closed.
    boolean resume() {
        if (isClosed() || !paused) {
            return false;
        }
        paused = false;
        if (gate != null) {
            gate.resume();
        }
        SessionIndex index = environment.index();
        index.opening(this);
        shownTitle = wantedTitle;
        if (!window.reopen(shownTitle)) {
            index.remove(this);
            finishClose(CloseReason.PLUGIN);
            return false;
        }
        index.put(this);
        dispatch(() -> canvas.broadcast(Dispatch.direct(new ScreenResumeEvent(viewer), viewer)));
        return true;
    }

    /// Ends this paused screen without touching the screens below, because navigation skips past it.
    void endPaused() {
        if (paused && !isClosed()) {
            handingOff = true;
            finishClose(CloseReason.SCREEN);
        }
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
        if (isClosed()) {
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

    /// Handles the window closing: the screen **pauses** for a pushed screen, **opens again** if it is locked, or
    /// ends. Either way the window is emptied, so it gives nothing back.
    ///
    /// A session whose scope already ended, like during shutdown, still empties its window.
    ///
    /// @return whether the session ended, so it can be forgotten
    boolean handleClose(@NotNull CloseReason reason) {
        if (isReopening()) {
            return false;
        }
        if (isClosed()) {
            window.clear();
            return true;
        }
        if (pausing) {
            pause();
            return false;
        }

        CloseReason own = ownCloseReason;
        CloseReason actual = own != null ? own : reason;
        if (lock.holds(actual, viewer)) {
            window.clear();
            dispatch(() -> canvas.broadcast(Dispatch.direct(new ScreenCloseBlockedEvent(viewer, actual), viewer)));
            if (lock.tryReopen()) {
                relocking = true;
                scope.domain().executeLater(1, this::relock);
                return false;
            }
            environment.logger().warning("The locked screen of " + viewer.getName()
                    + " was closed too often too quickly, so it stays closed");
        }
        finishClose(actual);
        return true;
    }

    /// Empties and closes the window if the viewer still looks at it, then ends the session. **For shutdown**, where
    /// the close listener may no longer run: a disabled plugin's listeners are skipped.
    void shutDown() {
        if (window.isShowing()) {
            window.clear();
            closeWindow(CloseReason.SHUTDOWN);
        }
        if (!isClosed()) {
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

    /// Ends the session. A screen on top of a stack that closes for any reason but navigation **ends the screens below
    /// too**, top first.
    private void finishClose(@NotNull CloseReason reason) {
        boolean endsStack = !handingOff && !paused;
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
        InventorySession below = parent;
        if (endsStack && below != null && !below.isClosed()) {
            below.endStack(reason);
        }
    }

    private void endStack(@NotNull CloseReason reason) {
        paused = false;
        finishClose(reason);
    }

    private void pause() {
        paused = true;
        window.clear();
        dispatch(() -> canvas.broadcast(Dispatch.direct(new ScreenPauseEvent(viewer), viewer)));
        if (gate != null && options.freezesWhilePaused()) {
            gate.pause();
        }
    }

    /// Opens the locked window again, unless the viewer left, died, or another plugin opened something meanwhile
    /// without a strict lock.
    private void relock() {
        relocking = false;
        if (isClosed()) {
            return;
        }
        if (!viewer.isOnline() || viewer.isDead()) {
            finishClose(viewer.isOnline() ? CloseReason.DEATH : CloseReason.DISCONNECT);
            return;
        }
        InventoryType open = viewer.getOpenInventory().getType();
        if (open != InventoryType.CRAFTING && open != InventoryType.CREATIVE && !options.strictLock()) {
            finishClose(CloseReason.OPENED_OTHER);
            return;
        }

        SessionIndex index = environment.index();
        index.opening(this);
        shownTitle = wantedTitle;
        if (window.reopen(shownTitle)) {
            index.put(this);
        } else {
            index.remove(this);
            finishClose(CloseReason.PLUGIN);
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
        if (isClosed()) {
            return;
        }
        if (window.isShowing()) {
            closeWindow(CloseReason.SCREEN);
        } else if (paused || relocking) {
            finishClose(CloseReason.SCREEN);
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
        if (isClosed() || (!retitled && !reopenWanted) || !window.isShowing()) {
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
