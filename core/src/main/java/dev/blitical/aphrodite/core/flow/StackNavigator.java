package dev.blitical.aphrodite.core.flow;

import dev.blitical.aphrodite.Screen;
import dev.blitical.aphrodite.flow.ScreenNavigator;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.Objects;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The [ScreenNavigator] of one screen: **a stack of screens**, each pointing at the one below, whatever kind they
/// are.
///
/// - Pushing opens a screen on top; this one gives way, so it pauses instead of ending.
/// - Going back resumes a screen below over this one. This one **gives way quietly** while that happens, and only
///   ends once the other screen really shows. If it didn't, this one shows again.
/// - Everything waits for the next tick inside one of the screen's events, like closing.
/// - **Only the screen on top navigates**, see [StackedScreen#ask(Runnable, Runnable)].
public final class StackNavigator implements ScreenNavigator {

    private final @NotNull StackedScreen session;
    private final @NotNull ScreenStarters starters;

    public StackNavigator(@NotNull StackedScreen session, @NotNull ScreenStarters starters) {
        this.session = Objects.requireNonNull(session, "session");
        this.starters = Objects.requireNonNull(starters, "starters");
    }

    @Override
    public int depth() {
        return session.depth();
    }

    @Override
    public void push(@NotNull Screen screen) {
        pushWith(screen, null);
    }

    @Override
    public <R> void push(@NotNull Screen screen, @NotNull Class<R> type, @NotNull Consumer<? super R> onResult) {
        pushWith(screen, typed(type, onResult));
    }

    @Override
    public <R> void push(@NotNull Screen screen, @NotNull Class<R> type, @NotNull Scope owner,
            @NotNull Consumer<? super R> onResult, @NotNull Runnable onRefused) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(onRefused, "onRefused");
        Consumer<Object> sink = typed(type, onResult);
        Runnable refused = () -> {
            if (!owner.isClosed()) {
                onRefused.run();
            }
        };

        ensurePushable(screen);
        session.ask(() -> {
            if (owner.isClosed()) {
                return;
            }
            boolean opened;
            try {
                opened = starters.start(screen, session.viewer(), session, result -> {
                    if (!owner.isClosed()) {
                        sink.accept(result);
                    }
                }, session, true);
            } catch (RuntimeException exception) {
                refused.run();
                throw exception;
            }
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
    public void replace(@NotNull Screen screen) {
        Objects.requireNonNull(screen, "screen");
        ensureOwnerThread();
        starters.requireStackable(screen);
        session.navigate(() -> {
            // The result goes to the screen that asked for it. If that one ended, nobody hears it.
            StackedScreen below = session.openBelow();
            Consumer<Object> sink = below == session.parent() ? session.resultSink() : null;
            if (starters.start(screen, session.viewer(), below, sink, session, false)) {
                session.endPaused();
            }
        });
    }

    @Override
    public void home() {
        ensureOwnerThread();
        session.navigate(() -> {
            StackedScreen root = session;
            for (StackedScreen below = session.openBelow(); below != null; below = below.openBelow()) {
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
            StackedScreen owner = session.parent();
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

    private void pushWith(@NotNull Screen screen, @Nullable Consumer<Object> resultSink) {
        ensurePushable(screen);
        session.navigate(() -> starters.start(screen, session.viewer(), session, resultSink, session, true));
    }

    private void ensurePushable(@NotNull Screen screen) {
        Objects.requireNonNull(screen, "screen");
        ensureOwnerThread();
        starters.requireStackable(screen);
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
        StackedScreen below = session.openBelow();
        if (below == null) {
            session.close();
        } else {
            returnTo(below);
        }
    }

    /// Brings `target` back over this screen, then ends every screen from this one down to `target`.
    ///
    /// If `target` can't show again, like when another plugin refuses its window, the stack stays as it was: `target`
    /// stays paused, and this screen shows again.
    private void returnTo(@NotNull StackedScreen target) {
        boolean resumed;
        try {
            resumed = session.giveWay(false, target::resume);
        } catch (RuntimeException exception) {
            session.restore();
            throw exception;
        }
        if (!resumed) {
            session.restore();
            return;
        }
        for (StackedScreen skipped = session.parent(); skipped != null && skipped != target;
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
