package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.flow.ScreenNavigator;
import java.util.Objects;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The [ScreenNavigator] of one session: **a stack of sessions**, each pointing at the one below.
///
/// - Pushing opens a child session; the window change pauses this one, see [InventorySession#open].
/// - Going back resumes a session below over this one, while this one's window closing is a hand-off, so it doesn't
///   end the stack.
/// - Everything waits for the next tick inside an event of the window, like closing.
final class SessionNavigator implements ScreenNavigator {

    private final @NotNull InventorySession session;

    SessionNavigator(@NotNull InventorySession session) {
        this.session = Objects.requireNonNull(session, "session");
    }

    @Override
    public int depth() {
        return session.depth();
    }

    @Override
    public void push(@NotNull InventoryScreen screen) {
        Objects.requireNonNull(screen, "screen");
        pushWith(screen, null);
    }

    @Override
    public <R> void push(@NotNull InventoryScreen screen, @NotNull Class<R> type,
            @NotNull Consumer<? super R> onResult) {
        Objects.requireNonNull(screen, "screen");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(onResult, "onResult");
        pushWith(screen, result -> {
            if (type.isInstance(result)) {
                onResult.accept(type.cast(result));
            } else {
                session.scope().domain().report(new ClassCastException("A screen finished with a "
                        + result.getClass().getName() + ", but the screen below expected a " + type.getName()));
            }
        });
    }

    @Override
    public void back() {
        ensureOwnerThread();
        session.whenSafe(this::backNow);
    }

    @Override
    public void replace(@NotNull InventoryScreen screen) {
        Objects.requireNonNull(screen, "screen");
        ensureOwnerThread();
        session.whenSafe(() -> session.handOff(() -> InventorySession.open(session.environment(), screen,
                session.viewer(), session.parent(), session.resultSink())));
    }

    @Override
    public void home() {
        ensureOwnerThread();
        session.whenSafe(() -> {
            InventorySession root = session;
            while (root.parent() != null) {
                root = Objects.requireNonNull(root.parent());
            }
            if (root != session) {
                returnTo(root);
            }
        });
    }

    @Override
    public void finish(@NotNull Object result) {
        Objects.requireNonNull(result, "result");
        ensureOwnerThread();
        session.whenSafe(() -> {
            Consumer<Object> sink = session.resultSink();
            InventorySession below = session.parent();
            if (sink != null && below != null && !below.isClosed()) {
                sink.accept(result);
            }
            backNow();
        });
    }

    private void pushWith(@NotNull InventoryScreen screen, @Nullable Consumer<Object> resultSink) {
        ensureOwnerThread();
        if (session.depth() + 1 >= MAX_DEPTH) {
            throw new IllegalStateException("At most " + MAX_DEPTH + " screens can be stacked");
        }
        session.whenSafe(() -> InventorySession.open(session.environment(), screen, session.viewer(), session,
                resultSink));
    }

    private void backNow() {
        InventorySession below = session.parent();
        if (below == null || below.isClosed()) {
            session.close();
        } else {
            returnTo(below);
        }
    }

    /// Ends every paused screen between this one and `target`, then brings `target` back over this one.
    ///
    /// If another plugin refuses `target`'s window, `target` ends and this screen stays open.
    private void returnTo(@NotNull InventorySession target) {
        for (InventorySession skipped = session.parent(); skipped != null && skipped != target;
                skipped = skipped.parent()) {
            skipped.endPaused();
        }
        session.handOff(target::resume);
    }

    private void ensureOwnerThread() {
        if (!session.scope().domain().isOwnerThread()) {
            throw new IllegalStateException("Screens can only be navigated on the viewer's own thread");
        }
    }
}
