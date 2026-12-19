package dev.blitical.aphrodite.core.inventory;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import dev.blitical.aphrodite.core.canvas.CanvasSession;
import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.core.flow.CloseLock;
import dev.blitical.aphrodite.core.flow.StackNavigator;
import dev.blitical.aphrodite.core.flow.StackedScreen;
import dev.blitical.aphrodite.core.inventory.input.InputHost;
import dev.blitical.aphrodite.core.inventory.input.SessionTextInput;
import dev.blitical.aphrodite.core.inventory.menu.MenuContext;
import dev.blitical.aphrodite.core.inventory.menu.MenuSupport;
import dev.blitical.aphrodite.core.inventory.menu.MenuSupports;
import dev.blitical.aphrodite.core.inventory.window.LowerInventory;
import dev.blitical.aphrodite.core.inventory.window.SessionClientDisplay;
import dev.blitical.aphrodite.core.inventory.window.SessionPackets;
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
import dev.blitical.aphrodite.flow.ScreenNavigator;
import dev.blitical.aphrodite.flow.ScreenOptions;
import dev.blitical.aphrodite.inventory.ClickArea;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.ItemIds;
import dev.blitical.aphrodite.inventory.click.RecipeBookClick;
import dev.blitical.aphrodite.inventory.display.ClientDisplay;
import dev.blitical.aphrodite.inventory.input.TextInput;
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
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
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
///   or the stack ends. See [StackNavigator].
/// - **A locked screen opens again** on the next tick when the player closes it. See [CloseLock].
final class InventorySession implements StackedScreen, MenuContext, InputHost {

    private static final long RETIRE_WINDOW_TICKS = 100;

    private final @NotNull Player viewer;
    private final @NotNull SessionEnvironment environment;
    private final @NotNull Scope scope;
    private final @Nullable PauseGate gate;
    private final @Nullable StackedScreen parent;
    private final @Nullable Consumer<Object> resultSink;
    private final int depth;
    private final @NotNull ScreenOptions options;
    private final @NotNull CloseLock lock;
    private final @NotNull StackNavigator navigator;
    private final @NotNull MenuKind<?> kind;
    private final @NotNull CanvasSession<ItemCell> canvas;
    private final @NotNull RenderRegistry registry;
    private final @NotNull PacketFeatures packets;
    private final @NotNull MenuWindow window;
    private final @NotNull SessionPackets windowPackets;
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
    private boolean pausingSilently;
    private boolean paused;
    private boolean pauseAnnounced;
    private boolean relocking;
    private boolean handingOff;
    private boolean navigating;
    private boolean steppingOut;
    private boolean awaitingInput;
    private @Nullable LowerInventory lower;

    private InventorySession(@NotNull Player viewer, @NotNull Scope scope, @NotNull SessionEnvironment environment,
            @NotNull InventoryScreen screen, @Nullable StackedScreen parent, @Nullable Consumer<Object> resultSink) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.environment = Objects.requireNonNull(environment, "environment");
        this.packets = environment.packets();
        this.scope = Objects.requireNonNull(scope, "scope");
        this.gate = scope instanceof ReactiveScope reactiveScope ? reactiveScope.gate() : null;
        this.parent = parent;
        this.resultSink = resultSink;
        this.depth = parent == null ? 0 : parent.depth() + 1;
        this.options = screen.options();
        this.lock = new CloseLock(scope, options);
        this.navigator = new StackNavigator(this, environment.starters());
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
        this.windowPackets = new SessionPackets(viewer, packets.optional());
        this.liveSlots = new WindowSlot[size];
        this.controls = support.createControls(this);
        scope.provide(ScreenNavigator.KEY, navigator);
        scope.provide(TextInput.KEY, new SessionTextInput(this, environment.inputs()));
        scope.provide(ClientDisplay.KEY, new SessionClientDisplay(viewer, packets, windowPackets,
                environment.mapIds()));
    }

    /// Builds the session, runs the setup and opens the window, with nothing below it. **Viewer's thread only.**
    ///
    /// @return whether the window opened
    static boolean open(@NotNull SessionEnvironment environment, @NotNull InventoryScreen screen,
            @NotNull Player viewer) {
        return open(environment, screen, viewer, null, null, null, false);
    }

    /// Builds the session, runs the setup and opens the window. **Viewer's thread only.**
    ///
    /// - If the setup throws, or another plugin cancels the opening, the session's scope is closed.
    /// - The `displaced` screen's window closing for this one **pauses** it instead of ending it. If the opening
    ///   fails after that, it shows again.
    ///
    /// @param parent     the screen below this one, or null
    /// @param resultSink takes what this screen [finishes](StackNavigator#finish(Object)) with, or null
    /// @param displaced  the screen whose window this one replaces, or null
    /// @param announce   whether `displaced` hears that it paused, and freezes if it asked to
    /// @return whether the window opened
    static boolean open(@NotNull SessionEnvironment environment, @NotNull InventoryScreen screen,
            @NotNull Player viewer, @Nullable StackedScreen parent, @Nullable Consumer<Object> resultSink,
            @Nullable StackedScreen displaced, boolean announce) {
        Reactive reactive = environment.reactive();
        ScreenGuard<InventorySession> guard = environment.guard();
        SessionIndex index = environment.index();
        Scope scope = reactive.rootScope(reactive.domain(viewer));
        InventorySession session = null;
        try {
            session = new InventorySession(viewer, scope, environment, screen, parent, resultSink);
            InventorySession tracked = session;
            guard.track(session);
            scope.onCleanup(() -> {
                // While shutting down, the session stays findable until its window really closed.
                if (guard.scopeEnded(tracked)) {
                    index.remove(tracked);
                }
            });

            SessionCanvas setupCanvas = new SessionCanvas(session, session.canvas);
            Tracker.runUntracked(() -> screen.setup().accept(setupCanvas));

            // A live title still waiting for a value from another domain opens with the fixed title, then follows.
            scope.effect(tracked::followTitle);
            scope.effect(tracked::followLock);
            session.shownTitle = session.wantedTitle;
            session.window.create(session.shownTitle);
            for (int slot = 0; slot < session.size; slot++) {
                int committedSlot = slot;
                scope.effect(() -> tracked.commit(committedSlot));
            }

            index.opening(session);
            session.windowPackets.opening(session.window.current(), session::closeHeld);
            if (displaced == null) {
                session.showWindow();
            } else {
                displaced.giveWay(announce, session::showWindow);
            }
            if (!session.window.isShowing()) {
                session.windowPackets.hidden();
                index.remove(session);
                session.window.clear();
                scope.close();
                if (displaced != null) {
                    displaced.restore();
                }
                return false;
            }
            session.opened = true;
            index.put(session);
            if (!session.wantedTitle.equals(session.shownTitle)) {
                session.requestReopen();
            }
            return true;
        } catch (RuntimeException exception) {
            abandonOpening(session, scope, displaced, exception);
            throw exception;
        }
    }

    /// Undoes an opening that threw, so the screen it displaced shows again **even if cleaning up throws too**.
    private static void abandonOpening(@Nullable InventorySession session, @NotNull Scope scope,
            @Nullable StackedScreen displaced, @NotNull RuntimeException failure) {
        try {
            if (session != null) {
                session.windowPackets.hidden();
                session.environment.index().remove(session);
                session.window.clear();
            }
            scope.close();
        } catch (RuntimeException cleanup) {
            failure.addSuppressed(cleanup);
        } finally {
            if (displaced != null) {
                try {
                    displaced.restore();
                } catch (RuntimeException restoring) {
                    failure.addSuppressed(restoring);
                }
            }
        }
    }

    @Override
    public @NotNull Scope scope() {
        return scope;
    }

    private boolean showWindow() {
        viewer.openInventory(window.current());
        return window.isShowing();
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

    /// The lower inventory this screen draws over, made the first time it is asked for.
    ///
    /// @throws IllegalStateException if PacketEvents is missing
    @NotNull LowerInventory lowerInventory() {
        LowerInventory drawn = lower;
        if (drawn == null) {
            packets.require();
            drawn = new LowerInventory(scope, viewer, ItemCellTransparency.INSTANCE, environment.interest(),
                    (item, cell) -> windowPackets.showLower(cell, item));
            lower = drawn;
            windowPackets.lower(drawn, opened && !paused && window.isShowing() ? window.current() : null);
        }
        return drawn;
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

    @NotNull ScreenNavigator navigator() {
        return navigator;
    }

    @Override
    public @Nullable StackedScreen parent() {
        return parent;
    }

    @Override
    public @Nullable Consumer<Object> resultSink() {
        return resultSink;
    }

    @Override
    public int depth() {
        return depth;
    }

    @Override
    public boolean isClosed() {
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

    @Override
    public void ask(@NotNull Runnable action, @NotNull Runnable refused) {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(refused, "refused");
        if (paused || relocking || navigating || isClosed()) {
            refused.run();
            return;
        }
        if (dispatching > 0 || !opened) {
            scope.domain().executeLater(1, () -> navigateNow(action, refused));
        } else {
            navigateNow(action, refused);
        }
    }

    @Override
    public boolean pauseForInput() {
        if (!window.isShowing()) {
            return false;
        }
        steppingOut = true;
        try {
            viewer.closeInventory(InventoryCloseEvent.Reason.PLUGIN);
        } finally {
            steppingOut = false;
        }
        awaitingInput = paused && !isClosed();
        if (awaitingInput) {
            environment.index().waiting(this);
        }
        return awaitingInput;
    }

    /// Shows the screen again, **unless the viewer looks at another window by now**: then it ends instead of
    /// covering that window.
    @Override
    public void resumeAfterInput() {
        if (!awaitingInput || isClosed()) {
            return;
        }
        awaitingInput = false;
        environment.index().notWaiting(this);
        InventoryType open = viewer.getOpenInventory().getType();
        if (open != InventoryType.CRAFTING && open != InventoryType.CREATIVE) {
            paused = false;
            finishClose(CloseReason.OPENED_OTHER);
            return;
        }
        restore();
    }

    /// Ends this screen if it waits for typed text, because something took the viewer away from it, like a death or
    /// another window opening.
    ///
    /// @return whether it ended
    boolean endInput(@NotNull CloseReason reason) {
        return awaitingInput && endWaiting(reason);
    }

    /// Runs `opening`, during which this screen's window closing for another screen **pauses it**.
    @Override
    public boolean giveWay(boolean announce, @NotNull BooleanSupplier opening) {
        pausing = true;
        pausingSilently = !announce;
        try {
            boolean shown = opening.getAsBoolean();
            if (shown && !paused && !isClosed() && window.isShowing()) {
                // Something showed without a window of its own, like a dialog, so this window steps aside by itself.
                viewer.closeInventory(InventoryCloseEvent.Reason.OPEN_NEW);
            }
            return shown;
        } finally {
            pausing = false;
            pausingSilently = false;
        }
    }

    /// Shows this screen again if it paused for an opening that then failed. If another plugin refuses that too,
    /// **the stack ends**, since nothing else could show.
    @Override
    public void restore() {
        if (paused && !isClosed() && !resume()) {
            paused = false;
            finishClose(CloseReason.PLUGIN);
        }
    }

    /// Brings this paused screen back over whatever the viewer looks at, with the same state.
    ///
    /// - What changed while it was paused is **drawn before the window opens**, so it opens up to date.
    /// - If another plugin refuses the window, it **stays paused**, frozen again if it was.
    ///
    /// @return whether it shows again
    @Override
    public boolean resume() {
        if (isClosed() || !paused) {
            return false;
        }
        boolean frozen = gate != null && gate.isPaused();
        if (gate != null) {
            gate.resume();
        }
        environment.reactive().flush(scope.domain());
        if (isClosed()) {
            return false;
        }

        SessionIndex index = environment.index();
        index.opening(this);
        shownTitle = wantedTitle;
        boolean shown;
        try {
            shown = reopenWindow();
        } catch (RuntimeException exception) {
            index.remove(this);
            if (!isClosed()) {
                window.detach();
                window.clear();
                if (frozen) {
                    gate.pause();
                }
            }
            throw exception;
        }
        if (!shown) {
            index.remove(this);
            if (!isClosed()) {
                window.detach();
                window.clear();
                if (frozen) {
                    gate.pause();
                }
            }
            return false;
        }
        paused = false;
        boolean announced = pauseAnnounced;
        pauseAnnounced = false;
        index.put(this);
        if (announced) {
            broadcast(new ScreenResumeEvent(viewer));
        }
        return true;
    }

    /// Ends this paused screen without touching the screens below, because navigation skips past it.
    @Override
    public void endPaused() {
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

    @Override
    public void close() {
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
        int rawSlot = event.getRawSlot();
        // Taken for every click, so the clicks remembered from the network stay in step with Paper's.
        boolean sentEarly = windowPackets.clickedStale(rawSlot);
        if (isClosed()) {
            return;
        }
        LowerInventory drawn = lower;
        int lowerCell = drawn == null ? -1 : drawn.cellOf(rawSlot);
        if (drawn != null && lowerCell >= 0) {
            clickLower(event, drawn, lowerCell, sentEarly, deniedBefore);
            return;
        }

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
        boolean stale = sentEarly || isOutdated(id) || isOutdated(cursorId);

        Click click = new Click(viewer, target, rawSlot, area, event.getClick(), event.getAction(),
                event.getHotbarButton(), cursorId, stale, deniedBefore);
        int clicked = cell;
        Dispatch dispatch = new Dispatch(click, null, viewer, target, false, liveSlot(cell));
        dispatch(() -> canvas.dispatch(dispatch, clicked));
        event.setCancelled(deniedBefore || click.cancelsVanilla());
    }

    /// A click on the lower inventory the screen draws over goes to what is drawn there. **Vanilla never handles
    /// it**, since the items the player sees there aren't theirs.
    private void clickLower(@NotNull InventoryClickEvent event, @NotNull LowerInventory drawn, int cell,
            boolean stale, boolean denied) {
        Target target = Target.slot(event.getRawSlot());
        Click click = new Click(viewer, target, event.getRawSlot(), ClickArea.PLAYER, event.getClick(),
                event.getAction(), event.getHotbarButton(), ItemIds.read(event.getCursor()), stale, denied);
        Dispatch dispatch = new Dispatch(click, null, viewer, target, false, null);
        dispatch(() -> drawn.dispatch(dispatch, cell));
    }

    /// Cancels drags that touch the screen, and tells **each element they touch**. Drags only inside the viewer's own
    /// inventory are left alone.
    void handleDrag(@NotNull InventoryDragEvent event) {
        boolean deniedBefore = event.isCancelled();
        InventoryView view = event.getView();
        Set<Integer> rawSlots = Set.copyOf(event.getRawSlots());
        List<Dispatch> touched = new ArrayList<>();
        List<Integer> cells = new ArrayList<>();
        LowerInventory drawn = lower;
        boolean overLower = false;
        for (int rawSlot : rawSlots) {
            int windowSlot = window.windowSlot(view, rawSlot);
            if (windowSlot >= 0) {
                touched.add(dragDispatch(event, rawSlots, rawSlot, windowSlot, cells, deniedBefore));
            } else if (drawn != null && drawn.cellOf(rawSlot) >= 0) {
                overLower = true;
            }
        }
        if (touched.isEmpty()) {
            // The lower inventory shows the screen's items, so dragging the player's own items across it is refused.
            if (overLower) {
                event.setCancelled(true);
            }
            return;
        }
        event.setCancelled(true);
        // Every target and the element shown there were found first. A handler changing the screen, like switching
        // tabs, skips the targets whose element went away instead of handing them to whatever shows there now.
        Object[] owners = new Object[cells.size()];
        for (int index = 0; index < owners.length; index++) {
            owners[index] = canvas.ownerAt(cells.get(index));
        }
        for (int index = 0; index < touched.size() && !isClosed(); index++) {
            Dispatch dispatch = touched.get(index);
            int cell = cells.get(index);
            if (canvas.ownerAt(cell) == owners[index]) {
                dispatch(() -> canvas.dispatch(dispatch, cell));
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
        // Swapping its own window closes the old one for the new one. Anything else on the way, like a death, counts.
        if (isReopening() && reason == CloseReason.OPENED_OTHER) {
            return false;
        }
        if (isClosed()) {
            window.clear();
            return true;
        }
        // Only the close the opening window causes pauses. Anything else on the way, like a death, still ends it.
        if (pausing && reason == CloseReason.OPENED_OTHER) {
            pause(!pausingSilently);
            return false;
        }
        if (steppingOut && reason == CloseReason.PLUGIN) {
            pause(true);
            return false;
        }

        CloseReason own = ownCloseReason;
        CloseReason actual = own != null ? own : reason;
        if (holds(actual)) {
            window.detach();
            window.clear();
            broadcast(new ScreenCloseBlockedEvent(viewer, actual));
            if (lock.tryReopen()) {
                relocking = true;
                environment.index().waiting(this);
                scope.domain().executeLater(1, this::relock);
                return false;
            }
            environment.logger().warning("The locked screen of " + viewer.getName()
                    + " was closed too often too quickly, so it stays closed");
        }
        finishClose(actual);
        return true;
    }

    /// Ends a screen without a window when its viewer quits, so it still hears the close: a locked one waiting to
    /// open again, or one waiting for typed text.
    ///
    /// @return whether it ended
    boolean endWaiting(@NotNull CloseReason reason) {
        if (!(relocking || awaitingInput) || isClosed()) {
            return false;
        }
        relocking = false;
        awaitingInput = false;
        paused = false;
        environment.index().notWaiting(this);
        finishClose(reason);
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
        if (!window.isWritable(event.getView())) {
            return;
        }
        event.setResult(window.renderedResult());
        handleMenuEvent(event);
    }

    /// Puts the rendered result back after a crafting table computed its own.
    void handlePrepare(@NotNull PrepareItemCraftEvent event) {
        if (!window.isWritable(event.getView())) {
            return;
        }
        event.getInventory().setResult(window.renderedResult());
        handleMenuEvent(event);
    }

    /// The dispatch of the drag over `rawSlot`, adding the cell it goes to onto `cells`.
    private @NotNull Dispatch dragDispatch(@NotNull InventoryDragEvent event, @NotNull Set<Integer> rawSlots,
            int rawSlot, int windowSlot, @NotNull List<Integer> cells, boolean denied) {
        long id = ItemIds.read(event.getView().getItem(rawSlot));
        Target target = id == ItemIds.NONE ? Target.slot(rawSlot) : Target.item(id);
        RenderRecord record = id == ItemIds.NONE ? null : registry.find(id);
        int cell = record != null && !record.isRetired() ? record.slot() : windowSlot;
        cells.add(cell);

        Drag drag = new Drag(viewer, target, rawSlot, rawSlots, event.getType(), event.getNewItems().get(rawSlot),
                event.getOldCursor(), denied);
        return new Dispatch(drag, null, viewer, target, false, liveSlot(cell));
    }

    /// Tells the whole screen the viewer clicked `recipe` in their recipe book.
    void handleRecipeBookClick(@NotNull NamespacedKey recipe, boolean makeAll) {
        if (!isClosed() && !paused) {
            broadcast(new RecipeBookClick(viewer, recipe, makeAll));
        }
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
    ///
    /// Failing close handlers and cleanups are reported, and **never stop the screens below from ending**.
    private void finishClose(@NotNull CloseReason reason) {
        // A screen waiting for typed text is still the top one, even though it paused.
        boolean endsStack = !handingOff && (!paused || awaitingInput);
        closing = true;
        hidePackets();
        environment.index().notWaiting(this);
        window.detach();
        try {
            broadcast(new ScreenCloseEvent(viewer, reason));
        } finally {
            window.clear();
            try {
                scope.close();
            } catch (RuntimeException exception) {
                scope.domain().report(exception);
            }
        }
        StackedScreen below = openBelow();
        if (endsStack && below != null) {
            below.endStack(reason);
        }
    }

    @Override
    public void endStack(@NotNull CloseReason reason) {
        paused = false;
        finishClose(reason);
    }

    /// Pauses without letting anything reach the closing window, whose items the game hands back to the player.
    private void pause(boolean announce) {
        paused = true;
        hidePackets();
        pauseAnnounced = announce;
        window.detach();
        window.clear();
        if (!announce) {
            return;
        }
        if (gate != null && options.freezesWhilePaused()) {
            gate.pause();
        }
        broadcast(new ScreenPauseEvent(viewer));
    }

    private void navigateNow(@NotNull Runnable action, @NotNull Runnable refused) {
        if (!opened || paused || relocking || navigating || isClosed()) {
            refused.run();
            return;
        }
        navigating = true;
        try {
            action.run();
        } finally {
            navigating = false;
        }
    }

    /// Whether the lock undoes closing for `reason`. A failing `closable` signal counts as closable.
    private boolean holds(@NotNull CloseReason reason) {
        try {
            return lock.holds(reason, viewer);
        } catch (RuntimeException exception) {
            scope.domain().report(exception);
            return false;
        }
    }

    /// Sends `event` to the whole screen. A failing handler is reported, so closing and pausing always finish.
    private void broadcast(@NotNull Object event) {
        try {
            dispatch(() -> canvas.broadcast(Dispatch.direct(event, viewer)));
        } catch (RuntimeException exception) {
            scope.domain().report(exception);
        }
    }

    /// Opens the locked window again, unless the viewer left, died, or another plugin opened something meanwhile
    /// without a strict lock.
    private void relock() {
        relocking = false;
        environment.index().notWaiting(this);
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
        if (reopenWindow()) {
            index.put(this);
            lock.reopened();
        } else if (!isClosed()) {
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

    /// Opens a new window with the shown title. **If the screen ended while the window swapped**, like through a
    /// death in another plugin's close listener, the new window closes again.
    ///
    /// @return whether the screen shows its new window
    private boolean reopenWindow() {
        // The new window is the same kind as the old one, so the old view tells what its slots are.
        windowPackets.opening(window.current(), this::closeHeld);
        boolean shown = window.reopen(shownTitle);
        if (isClosed()) {
            if (window.isShowing()) {
                closeWindow(CloseReason.SCREEN);
            }
            return false;
        }
        if (!shown) {
            windowPackets.hidden();
        }
        return shown;
    }

    /// The window went away, or another screen's window replaces it.
    private void hidePackets() {
        windowPackets.hidden();
    }

    private void followLock() {
        boolean locked;
        try {
            locked = lock.locksPlayer(viewer);
        } catch (RuntimeException exception) {
            scope.domain().report(exception);
            locked = false;
        }
        windowPackets.locked(locked);
    }

    /// The client closed window `held` while the screen was locked, and PacketEvents undid it. **Network thread.**
    private void closeHeld(@NotNull PacketHooks.Window held) {
        scope.domain().execute(() -> {
            if (isClosed() || !window.isShowing() || !windowPackets.isCurrent(held)) {
                return;
            }
            // The lock may have opened since. Then the close the client asked for happens after all.
            if (paused || relocking || !holds(CloseReason.PLAYER)) {
                closeWindow(CloseReason.PLAYER);
                return;
            }
            broadcast(new ScreenCloseBlockedEvent(viewer, CloseReason.PLAYER));
            viewer.updateInventory();
        });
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

        if (!reopenWanted && windowPackets.retitle(window.current(), wantedTitle)) {
            shownTitle = wantedTitle;
            return;
        }
        reopenWanted = false;
        shownTitle = wantedTitle;
        if (!reopenWindow() && !isClosed()) {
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
