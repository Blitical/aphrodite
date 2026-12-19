package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.flow.ScreenNavigator;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.Objects;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The [ScreenNavigator] of one session: **a stack of sessions**, each pointing at the one below.
///
/// - Pushing opens a child session; the window change pauses this one, see [InventorySession#open].
/// - Going back resumes a session below over this one. This one **steps aside quietly** while that happens, and only
///   ends once the other window really opened. If it didn't, this one shows again.
/// - Everything waits for the next tick inside an event of the window, like closing.
/// - **Only the screen on top navigates**, see [InventorySession#navigate(Runnable)].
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
        pushWith(screen, typed(type, onResult));
    }

    @Override
    public <R> void push(@NotNull InventoryScreen screen, @NotNull Class<R> type, @NotNull Scope owner,
            @NotNull Consumer<? super R> onResult, @NotNull Runnable onRefused) {
        Objects.requireNonNull(screen, "screen");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(onRefused, "onRefused");
        Consumer<Object> sink = typed(type, onResult);
        Runnable refused = () -> {
            if (!owner.isClosed()) {
                onRefused.run();
            }
        };

        ensurePushable();
        session.ask(() -> {
            if (owner.isClosed()) {
                return;
            }
            boolean opened = InventorySession.open(session.environment(), screen, session.viewer(), session,
                    result -> {
                        if (!owner.isClosed()) {
                            sink.accept(result);
                        }
                    }, session, true);
            if (!opened) {
                refused.run();
            }
        }, refused);
    }

    @Override
    public void back() {
        ensureOwnerThread();
        session.navigate(this::backNow);
    }

    @Override
    public void replace(@NotNull InventoryScreen screen) {
        Objects.requireNonNull(screen, "screen");
        ensureOwnerThread();
        session.navigate(() -> {
            // The result goes to the screen that asked for it. If that one ended, nobody hears it.
            InventorySession below = session.openBelow();
            Consumer<Object> sink = below == session.parent() ? session.resultSink() : null;
            boolean replaced = InventorySession.open(session.environment(), screen, session.viewer(), below, sink,
                    session, false);
            if (replaced) {
                session.endPaused();
            }
        });
    }

    @Override
    public void home() {
        ensureOwnerThread();
        session.navigate(() -> {
            InventorySession root = session;
            for (InventorySession below = session.openBelow(); below != null; below = below.openBelow()) {
                root = below;
            }
            if (root != session) {
                returnTo(root);
            }
        });
    }

    /// Hands `result` to the screen below, then goes back to it. **Only the first call counts**, because the screen
    /// is navigating from then on.
    @Override
    public void finish(@NotNull Object result) {
        Objects.requireNonNull(result, "result");
        ensureOwnerThread();
        session.navigate(() -> {
            Consumer<Object> sink = session.resultSink();
            InventorySession owner = session.parent();
            if (sink != null && owner != null && !owner.isClosed()) {
                try {
                    sink.accept(result);
                } catch (RuntimeException exception) {
                    session.scope().domain().report(exception);
                }
            }
            backNow();
        });
    }

    private void pushWith(@NotNull InventoryScreen screen, @Nullable Consumer<Object> resultSink) {
        ensurePushable();
        session.navigate(() -> InventorySession.open(session.environment(), screen, session.viewer(), session,
                resultSink, session, true));
    }

    private void ensurePushable() {
        ensureOwnerThread();
        if (session.depth() + 1 >= MAX_DEPTH) {
            throw new IllegalStateException("At most " + MAX_DEPTH + " screens can be stacked");
        }
    }

    private <R> @NotNull Consumer<Object> typed(@NotNull Class<R> type, @NotNull Consumer<? super R> onResult) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(onResult, "onResult");
        return result -> {
            if (type.isInstance(result)) {
                onResult.accept(type.cast(result));
            } else {
                session.scope().domain().report(new ClassCastException("A screen finished with a "
                        + result.getClass().getName() + ", but the screen below expected a " + type.getName()));
            }
        };
    }

    private void backNow() {
        InventorySession below = session.openBelow();
        if (below == null) {
            session.close();
        } else {
            returnTo(below);
        }
    }

    /// Brings `target` back over this screen, then ends every screen from this one down to `target`.
    ///
    /// If another plugin refuses `target`'s window, the stack stays as it was: `target` stays paused, and this screen
    /// shows again.
    private void returnTo(@NotNull InventorySession target) {
        if (!session.stepAside(target::resume)) {
            session.restore();
            return;
        }
        for (InventorySession skipped = session.parent(); skipped != null && skipped != target;
                skipped = skipped.parent()) {
            skipped.endPaused();
        }
        session.endPaused();
    }

    private void ensureOwnerThread() {
        if (!session.scope().domain().isOwnerThread()) {
            throw new IllegalStateException("Screens can only be navigated on the viewer's own thread");
        }
    }
}
