package dev.blitical.aphrodite.core.dialog;

import dev.blitical.aphrodite.core.canvas.LayerActivity;
import dev.blitical.aphrodite.core.canvas.MountContext;
import dev.blitical.aphrodite.core.canvas.MountEnvironment;
import dev.blitical.aphrodite.core.canvas.Mounter;
import dev.blitical.aphrodite.core.dialog.DialogView.ButtonView;
import dev.blitical.aphrodite.core.dialog.DialogView.InputView;
import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.event.Fallbacks;
import dev.blitical.aphrodite.core.event.HandlerChain;
import dev.blitical.aphrodite.core.flow.CloseLock;
import dev.blitical.aphrodite.core.flow.StackNavigator;
import dev.blitical.aphrodite.core.flow.StackedScreen;
import dev.blitical.aphrodite.core.layout.ElementLayer;
import dev.blitical.aphrodite.core.layout.Layer;
import dev.blitical.aphrodite.core.reactive.ReactiveScope;
import dev.blitical.aphrodite.core.reactive.graph.PauseGate;
import dev.blitical.aphrodite.core.reactive.graph.PendingValue;
import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.core.reactive.graph.Tracker;
import dev.blitical.aphrodite.dialog.BodyCell;
import dev.blitical.aphrodite.dialog.ButtonCell;
import dev.blitical.aphrodite.dialog.DialogClick;
import dev.blitical.aphrodite.dialog.DialogInput;
import dev.blitical.aphrodite.dialog.DialogScreen;
import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import dev.blitical.aphrodite.event.lifecycle.ScreenCloseBlockedEvent;
import dev.blitical.aphrodite.event.lifecycle.ScreenCloseEvent;
import dev.blitical.aphrodite.event.lifecycle.ScreenPauseEvent;
import dev.blitical.aphrodite.event.lifecycle.ScreenResumeEvent;
import dev.blitical.aphrodite.flow.ScreenNavigator;
import dev.blitical.aphrodite.flow.ScreenOptions;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import io.papermc.paper.dialog.DialogResponseView;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One viewer's open [DialogScreen].
///
/// - Everything lives in one root scope in the viewer's domain.
/// - One effect works out what the dialog shows. It is sent again **only when that changed**: right away if the
///   screen [refreshes on change](DialogScreen#refreshesOnChange()), otherwise after the next click.
/// - **The game says nothing when a dialog goes away**, except through its exit button, which Escape clicks. So
///   whatever replaces it says so: another dialog through [PaperDialogs], a window through [DialogListener].
/// - Navigation and closing asked for by handlers run **once the outermost handler finished**. Closing wins: it
///   refuses the navigation asked for alongside it.
/// - A click only counts for **a button of the latest showing**, checked before what the player entered is taken.
/// - Parts still waiting for a value from another domain are left out until it arrives.
/// - Viewer's thread only.
final class DialogSession implements StackedScreen {

    private static final @NotNull AtomicLong IDS = new AtomicLong();

    private final long id = IDS.incrementAndGet();
    private final @NotNull Player viewer;
    private final @NotNull Scope scope;
    private final @NotNull PaperDialogs dialogs;
    private final @Nullable PauseGate gate;
    private final @Nullable StackedScreen parent;
    private final @Nullable Consumer<Object> resultSink;
    private final int depth;
    private final @NotNull ScreenOptions options;
    private final boolean refreshesOnChange;
    private final @NotNull CloseLock lock;
    private final @NotNull StackNavigator navigator;
    private final @NotNull HandlerChain broadcast = new HandlerChain();
    private final @NotNull Fallbacks fallbacks = new Fallbacks();
    private final @NotNull MountEnvironment<BodyCell> bodyEnvironment;
    private final @NotNull MountEnvironment<ButtonCell> buttonEnvironment;
    private final @NotNull MountContext root;
    private final @NotNull List<Layer<BodyCell>> body = new ArrayList<>();
    private final @NotNull List<DialogInput<?>> inputs = new ArrayList<>();
    private final @NotNull List<ElementLayer<ButtonCell>> actions = new ArrayList<>();
    private final @NotNull MutableSignal<Integer> parts;
    private final @NotNull Component fixedTitle;
    private final @NotNull MutableSignal<Signal<Component>> titleSource;
    private final @NotNull MutableSignal<Integer> columns;
    private final @NotNull List<Deferred> afterDispatch = new ArrayList<>();
    private @Nullable ElementLayer<ButtonCell> exit;
    private @Nullable ElementLayer<ButtonCell> sentExit;
    private @Nullable Scope exitScope;
    private @Nullable DialogView wanted;
    private @Nullable DialogView shown;
    private int version;
    private int dispatching;
    private boolean opened;
    private boolean showing;
    private boolean closing;
    private boolean closeScheduled;
    private @Nullable CloseReason pendingClose;
    private boolean pausing;
    private boolean pausingSilently;
    private boolean paused;
    private boolean pauseAnnounced;
    private boolean handingOff;
    private boolean navigating;

    private DialogSession(@NotNull Player viewer, @NotNull Scope scope, @NotNull PaperDialogs dialogs,
            @NotNull DialogScreen screen, @Nullable StackedScreen parent, @Nullable Consumer<Object> resultSink) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.scope = Objects.requireNonNull(scope, "scope");
        this.dialogs = Objects.requireNonNull(dialogs, "dialogs");
        this.gate = scope instanceof ReactiveScope reactiveScope ? reactiveScope.gate() : null;
        this.parent = parent;
        this.resultSink = resultSink;
        this.depth = parent == null ? 0 : parent.depth() + 1;
        this.options = screen.options();
        this.refreshesOnChange = screen.refreshesOnChange();
        this.lock = new CloseLock(scope, options);
        this.navigator = new StackNavigator(this, dialogs.starters());

        EventInterest interest = dialogs.interest();
        this.bodyEnvironment = new MountEnvironment<>(viewer, new PassTransparency<>(BodyCell.pass()), broadcast,
                interest);
        this.buttonEnvironment = new MountEnvironment<>(viewer, new PassTransparency<>(ButtonCell.pass()),
                broadcast, interest);
        this.root = new MountContext(scope, bodyEnvironment, new HandlerChain(), LayerActivity.ROOT);
        this.parts = scope.signal(0);
        this.fixedTitle = screen.title();
        this.titleSource = scope.signal(Signal.constant(fixedTitle));
        this.columns = scope.signal(2);
        scope.provide(ScreenNavigator.KEY, navigator);
        scope.onCleanup(fallbacks::releaseAll);
    }

    /// Builds the session, runs the setup and shows the dialog. **Viewer's thread only.**
    ///
    /// - If the setup throws, the session's scope is closed.
    /// - The `displaced` screen **pauses** instead of ending. If showing fails after that, it shows again.
    ///
    /// @param parent     the screen below this one, or null
    /// @param resultSink takes what this screen finishes with, or null
    /// @param displaced  the screen this one shows over, or null
    /// @param announce   whether `displaced` hears that it paused, and freezes if it asked to
    /// @return whether it shows
    static boolean open(@NotNull PaperDialogs dialogs, @NotNull DialogScreen screen, @NotNull Player viewer,
            @Nullable StackedScreen parent, @Nullable Consumer<Object> resultSink, @Nullable StackedScreen displaced,
            boolean announce) {
        Scope scope = dialogs.reactive().rootScope(dialogs.reactive().domain(viewer));
        try {
            DialogSession session = new DialogSession(viewer, scope, dialogs, screen, parent, resultSink);
            dialogs.track(session);
            scope.onCleanup(() -> dialogs.forget(session));

            SessionDialogCanvas canvas = new SessionDialogCanvas(session, session.root);
            Tracker.runUntracked(() -> screen.setup().accept(canvas));
            scope.effect(session::follow);

            boolean shows = displaced == null ? session.show() : displaced.giveWay(announce, session::show);
            if (!shows) {
                scope.close();
                if (displaced != null) {
                    displaced.restore();
                }
                return false;
            }
            session.opened = true;
            return true;
        } catch (RuntimeException exception) {
            abandonOpening(scope, displaced, exception);
            throw exception;
        }
    }

    /// Undoes an opening that threw, so the screen it displaced shows again **even if cleaning up throws too**.
    private static void abandonOpening(@NotNull Scope scope, @Nullable StackedScreen displaced,
            @NotNull RuntimeException failure) {
        try {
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

    long id() {
        return id;
    }

    @Override
    public @NotNull Player viewer() {
        return viewer;
    }

    @Override
    public @NotNull Scope scope() {
        return scope;
    }

    @Override
    public int depth() {
        return depth;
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
    public boolean isClosed() {
        return closing || scope.isClosed();
    }

    @NotNull ScreenNavigator navigator() {
        return navigator;
    }

    /// Whether one of its handlers runs right now, so opening another screen must wait.
    boolean isDispatching() {
        return dispatching > 0;
    }

    void addBody(@NotNull Element<BodyCell> element) {
        body.add(Mounter.element(element, scope.child(), bodyEnvironment, LayerActivity.ROOT));
        partsChanged();
    }

    void addInput(@NotNull DialogInput<?> input) {
        inputs.add(Objects.requireNonNull(input, "input"));
        partsChanged();
    }

    void addAction(@NotNull Element<ButtonCell> element) {
        actions.add(Mounter.element(element, scope.child(), buttonEnvironment, LayerActivity.ROOT));
        partsChanged();
    }

    void exit(@NotNull Element<ButtonCell> element) {
        Scope replaced = exitScope;
        Scope created = scope.child();
        exit = Mounter.element(element, created, buttonEnvironment, LayerActivity.ROOT);
        exitScope = created;
        if (replaced != null) {
            replaced.close();
        }
        partsChanged();
    }

    void columns(int count) {
        if (count < 1) {
            throw new IllegalArgumentException("A dialog has at least 1 column, got " + count);
        }
        columns.set(count);
    }

    void title(@NotNull Signal<Component> title) {
        titleSource.set(title);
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

    <E> void fallback(@NotNull Class<E> type, @NotNull Consumer<? super E> fallback) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(fallback, "fallback");
        fallbacks.set(type, bodyEnvironment.interest().listen(type, ListenOptions.DEFAULT), fallback);
    }

    @Override
    public void ask(@NotNull Runnable action, @NotNull Runnable refused) {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(refused, "refused");
        if (paused || navigating || pendingClose != null || isClosed()) {
            refused.run();
        } else if (!opened) {
            scope.domain().executeLater(1, () -> navigateNow(action, refused));
        } else if (dispatching > 0) {
            afterDispatch.add(new Deferred(action, refused));
        } else {
            navigateNow(action, refused);
        }
    }

    @Override
    public boolean giveWay(boolean announce, @NotNull BooleanSupplier opening) {
        pausing = true;
        pausingSilently = !announce;
        try {
            boolean opened = opening.getAsBoolean();
            if (opened && showing && !paused && !isClosed()) {
                // Whatever showed replaced the dialog on the game's side, even if nothing said so.
                displaced(CloseReason.OPENED_OTHER);
            }
            return opened;
        } finally {
            pausing = false;
            pausingSilently = false;
        }
    }

    @Override
    public void restore() {
        if (paused && !isClosed() && !resume()) {
            paused = false;
            finishClose(CloseReason.PLUGIN);
        }
    }

    /// Shows this paused dialog again, **up to date**: what changed while it was paused is worked out first.
    @Override
    public boolean resume() {
        if (isClosed() || !paused) {
            return false;
        }
        boolean frozen = gate != null && gate.isPaused();
        if (gate != null) {
            gate.resume();
        }
        dialogs.reactive().flush(scope.domain());
        if (isClosed()) {
            return false;
        }
        boolean shows;
        try {
            shows = show();
        } catch (RuntimeException exception) {
            refreeze(frozen);
            throw exception;
        }
        if (!shows) {
            refreeze(frozen);
            return false;
        }
        paused = false;
        boolean announced = pauseAnnounced;
        pauseAnnounced = false;
        if (announced) {
            broadcast(new ScreenResumeEvent(viewer));
        }
        return true;
    }

    @Override
    public void endPaused() {
        if (paused && !isClosed()) {
            handingOff = true;
            finishClose(CloseReason.SCREEN);
        }
    }

    @Override
    public void endStack(@NotNull CloseReason reason) {
        paused = false;
        finishClose(reason);
    }

    @Override
    public void close() {
        if (isClosed()) {
            return;
        }
        if (opened) {
            closeFor(CloseReason.SCREEN);
        } else if (!closeScheduled) {
            closeScheduled = true;
            scope.domain().executeLater(1, () -> closeFor(CloseReason.SCREEN));
        }
    }

    /// Ends this dialog for `reason`, **once the outermost handler finished** if one is running.
    void closeFor(@NotNull CloseReason reason) {
        if (isClosed()) {
            return;
        }
        if (dispatching > 0) {
            pendingClose = reason;
        } else {
            finishClose(reason);
        }
    }

    /// Something else showed over this dialog, so the game no longer shows it: it pauses while giving way, or ends.
    void displaced(@NotNull CloseReason reason) {
        if (isClosed() || !showing) {
            return;
        }
        showing = false;
        dialogs.notShowing(this);
        if (pausing) {
            pause(!pausingSilently);
        } else {
            closeFor(reason);
        }
    }

    /// The player clicked `button` of showing `clickedVersion`, having entered `response`.
    ///
    /// The button must be one the latest showing has, so what the player entered is only taken for a real click.
    /// It then hears the click **even if what they entered hides it**.
    void click(int clickedVersion, @NotNull String button, @Nullable DialogResponseView response) {
        if (!showing || paused || isClosed()) {
            return;
        }
        DialogView sent = shown;
        boolean isExit = PaperDialogFactory.EXIT.equals(button);
        ElementLayer<ButtonCell> clicked = isExit ? sentExit : sentAction(sent, button);
        if (sent == null || !isExit && clicked == null) {
            if (!refreshesOnChange) {
                // The game waits for an answer to a click on a button that no longer shows.
                send(current());
            }
            return;
        }
        DialogClick click = new DialogClick(viewer, isExit, clickedVersion != version);
        boolean asked;

        dispatching++;
        try {
            if (response != null) {
                acceptInputs(response);
            }
            Dispatch dispatch = Dispatch.direct(click, viewer);
            run(dispatch, () -> {
                Propagation routed = clicked != null ? clicked.deliver(dispatch) : Propagation.PASS;
                return routed == Propagation.PASS ? root.handlers().dispatch(dispatch, null) : routed;
            });
        } finally {
            dispatching--;
            asked = runAfterDispatch();
        }
        if (!showing || paused || isClosed()) {
            return;
        }
        if (!isExit) {
            refresh(!refreshesOnChange);
        } else if (asked) {
            // Escape closed it on the game's side, and whatever the handlers asked for left it showing.
            send(current());
        } else {
            exitByPlayer();
        }
    }

    /// Delivers a resolved event to the whole dialog. Dialogs have no cells, so **aimed events are dropped**.
    ///
    /// @param channel the bridge channel it came through, or null when published directly
    /// @param late whether it was handed over from another thread
    void deliver(@NotNull Object event, @Nullable Target target, @Nullable Object channel, boolean late) {
        if (isClosed() || !opened || target != null) {
            return;
        }
        Dispatch dispatch = new Dispatch(event, channel, viewer, null, late, null);
        dispatching++;
        try {
            run(dispatch, () -> broadcast.dispatch(dispatch, null));
        } finally {
            dispatching--;
            runAfterDispatch();
        }
        if (refreshesOnChange) {
            refresh(false);
        }
    }

    /// Ends the dialog for shutdown and takes it off the screen, **even if its scope was disposed already**.
    void shutDown() {
        closeFor(CloseReason.SHUTDOWN);
        if (showing && viewer.isOnline()) {
            showing = false;
            viewer.closeDialog();
        }
        dialogs.forget(this);
    }

    /// Shows the dialog over whatever the viewer looks at. A window is closed first, or the game would go back to it
    /// once the dialog closes.
    ///
    /// It is sent **before** displacing the dialog shown so far, so whatever that one's handlers show comes after it.
    private boolean show() {
        if (isClosed() || !viewer.isOnline()) {
            return false;
        }
        InventoryType open = viewer.getOpenInventory().getType();
        if (open != InventoryType.CRAFTING && open != InventoryType.CREATIVE) {
            viewer.closeInventory(InventoryCloseEvent.Reason.OPEN_NEW);
            if (isClosed()) {
                return false;
            }
        }
        showing = true;
        send(current());
        dialogs.showing(this);
        return showing && !isClosed();
    }

    private void follow() {
        wanted = render();
        if (refreshesOnChange && dispatching == 0) {
            Tracker.runUntracked(() -> refresh(false));
        }
    }

    /// Sends what the dialog shows now if it changed, or anyway if `always`, like when the game waits for an answer.
    private void refresh(boolean always) {
        if (!showing || paused || isClosed()) {
            return;
        }
        DialogView view = current();
        if (always || !view.equals(shown)) {
            send(view);
        }
    }

    private void send(@NotNull DialogView view) {
        version++;
        viewer.showDialog(PaperDialogFactory.create(view, id, version, !refreshesOnChange));
        shown = view;
        sentExit = view.exit() == null ? null : exit;
    }

    private @NotNull DialogView current() {
        DialogView view = wanted;
        return view != null ? view : Tracker.untracked(this::render);
    }

    /// What the dialog shows. **Tracked**, so the effect follows every part.
    private @NotNull DialogView render() {
        parts.get();
        Component title = ready(() -> titleSource.get().get());
        List<BodyCell> shownBody = new ArrayList<>(body.size());
        for (Layer<BodyCell> part : body) {
            BodyCell cell = ready(() -> part.read(0, 0));
            if (cell != null && !(cell instanceof BodyCell.Pass)) {
                shownBody.add(cell);
            }
        }
        List<ButtonView> shownActions = new ArrayList<>(actions.size());
        for (int index = 0; index < actions.size(); index++) {
            Layer<ButtonCell> action = actions.get(index);
            if (ready(() -> action.read(0, 0)) instanceof ButtonCell.Shown cell) {
                shownActions.add(new ButtonView(index, cell));
            }
        }
        Layer<ButtonCell> exitLayer = exit;
        ButtonCell exitShown = exitLayer == null ? null : ready(() -> exitLayer.read(0, 0));
        ButtonCell.Shown exitCell = exitShown instanceof ButtonCell.Shown cell ? cell : null;
        return new DialogView(title != null ? title : fixedTitle, shownBody, inputViews(), shownActions, exitCell,
                columns.get(), isClosable());
    }

    /// What `read` reads, or null while it waits for a value from another domain. Still tracked, so the effect runs
    /// again once the value arrives.
    private static <T> @Nullable T ready(@NotNull Supplier<T> read) {
        try {
            return read.get();
        } catch (PendingValue pending) {
            return null;
        }
    }

    /// Whether the player can close it with Escape. A failing `closable` signal counts as closable.
    private boolean isClosable() {
        try {
            return !lock.locksPlayer(viewer);
        } catch (PendingValue pending) {
            return true;
        } catch (RuntimeException exception) {
            scope.domain().report(exception);
            return true;
        }
    }

    private @NotNull List<InputView> inputViews() {
        List<InputView> views = new ArrayList<>(inputs.size());
        for (int index = 0; index < inputs.size(); index++) {
            int field = index;
            InputView view = ready(() -> DialogInputs.view(field, inputs.get(field)));
            if (view != null) {
                views.add(view);
            }
        }
        return views;
    }

    /// Writes what the player entered into the fields. The game shows exactly that, so it counts as shown.
    private void acceptInputs(@NotNull DialogResponseView response) {
        Tracker.runUntracked(() -> {
            for (int index = 0; index < inputs.size(); index++) {
                DialogInputs.apply(index, inputs.get(index), response);
            }
            DialogView before = shown;
            if (before != null) {
                shown = before.withInputs(inputViews());
            }
        });
    }

    /// The grid button `button` names, if `sent` showed it.
    private @Nullable ElementLayer<ButtonCell> sentAction(@Nullable DialogView sent, @NotNull String button) {
        if (sent == null) {
            return null;
        }
        int index;
        try {
            index = Integer.parseInt(button);
        } catch (NumberFormatException exception) {
            return null;
        }
        for (ButtonView action : sent.actions()) {
            if (action.index() == index) {
                return actions.get(index);
            }
        }
        return null;
    }

    /// The player clicked the exit button or pressed Escape, and no handler navigated or closed.
    private void exitByPlayer() {
        boolean holds;
        try {
            holds = lock.holds(CloseReason.PLAYER, viewer);
        } catch (RuntimeException exception) {
            scope.domain().report(exception);
            holds = false;
        }
        if (!holds) {
            finishClose(CloseReason.PLAYER);
            return;
        }
        broadcast(new ScreenCloseBlockedEvent(viewer, CloseReason.PLAYER));
        if (showing && !paused && !isClosed()) {
            // Escape is off while locked, but the lock may have closed after this showing went out.
            send(current());
        }
    }

    /// Runs what handlers asked for while they ran, once the outermost one finished.
    ///
    /// @return whether they asked to navigate or close
    private boolean runAfterDispatch() {
        if (dispatching > 0) {
            return false;
        }
        CloseReason reason = pendingClose;
        pendingClose = null;
        boolean asked = !afterDispatch.isEmpty() || reason != null;
        while (!afterDispatch.isEmpty()) {
            Deferred deferred = afterDispatch.removeFirst();
            try {
                if (reason != null) {
                    deferred.refused().run();
                } else {
                    navigateNow(deferred.action(), deferred.refused());
                }
            } catch (RuntimeException exception) {
                scope.domain().report(exception);
            }
        }
        if (reason != null && !isClosed()) {
            finishClose(reason);
        }
        return asked;
    }

    private void navigateNow(@NotNull Runnable action, @NotNull Runnable refused) {
        if (!opened || paused || navigating || isClosed()) {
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

    private void pause(boolean announce) {
        paused = true;
        showing = false;
        pauseAnnounced = announce;
        if (!announce) {
            return;
        }
        if (gate != null && options.freezesWhilePaused()) {
            gate.pause();
        }
        broadcast(new ScreenPauseEvent(viewer));
    }

    private void refreeze(boolean frozen) {
        if (frozen && gate != null && !isClosed()) {
            gate.pause();
        }
    }

    /// Ends the session. A dialog on top of a stack **ends the screens below too**, top first, unless navigation
    /// skips past it.
    ///
    /// Failing close handlers and cleanups are reported, and **never stop the screens below from ending**.
    private void finishClose(@NotNull CloseReason reason) {
        boolean endsStack = !handingOff && !paused;
        boolean wasShowing = showing;
        closing = true;
        showing = false;
        dialogs.notShowing(this);
        // Whatever replaced it already took it off the screen, and clearing it then would clear the replacement. It is
        // cleared before the close handlers run, so a dialog they show isn't cleared with it.
        if (wasShowing && reason != CloseReason.OPENED_OTHER && viewer.isOnline()) {
            viewer.closeDialog();
        }
        try {
            dialogs.transition(viewer, () -> broadcast(new ScreenCloseEvent(viewer, reason)));
        } finally {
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

    /// Sends `event` to the whole dialog.
    private void broadcast(@NotNull Object event) {
        Dispatch dispatch = Dispatch.direct(event, viewer);
        dispatching++;
        try {
            run(dispatch, () -> broadcast.dispatch(dispatch, null));
        } finally {
            dispatching--;
            runAfterDispatch();
        }
    }

    /// Routes `dispatch` untracked, runs the fallback if nobody consumed it, then **flushes** so its effects show
    /// right away. A failing handler is reported, so the click still gets its answer and closing always finishes.
    private void run(@NotNull Dispatch dispatch, @NotNull Supplier<Propagation> route) {
        try {
            Tracker.runUntracked(() -> {
                if (route.get() == Propagation.PASS) {
                    fallbacks.handle(dispatch);
                }
            });
        } catch (RuntimeException exception) {
            scope.domain().report(exception);
        }
        ReactiveDomain.of(scope.domain()).flush();
    }

    private void partsChanged() {
        Tracker.runUntracked(() -> parts.update(count -> count + 1));
    }

    /// Navigation a handler asked for, run once the outermost handler finished.
    private record Deferred(@NotNull Runnable action, @NotNull Runnable refused) {
    }
}
