package dev.blitical.aphrodite.core.reactive.graph;

import dev.blitical.aphrodite.core.reactive.owner.Owned;
import dev.blitical.aphrodite.core.reactive.owner.OwnedList;
import dev.blitical.aphrodite.reactive.Effect;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Runs a body, then **re-runs it from the domain's flush** after its dependencies change.
///
/// Nodes and cleanups created during a run **belong to that run** and are disposed before the next one.
public final class EffectNode extends ObserverNode implements Effect {

    private final @NotNull Runnable body;
    private final @Nullable Object origin;
    private @Nullable OwnedList runOwned;

    public EffectNode(@NotNull ReactiveDomain domain, @NotNull Runnable body, @Nullable Object origin) {
        super(domain);
        this.body = Objects.requireNonNull(body, "body");
        this.origin = origin;
    }

    /// Runs for the first time: **right away** on the owning thread, queued otherwise.
    public void start() {
        if (domain.isOwnerThread()) {
            run();
        } else {
            domain.execute(this::startQueued);
        }
    }

    /// Schedules the first run into the domain's next flush. **Owning thread only.**
    void startDeferred() {
        domain.schedule(this);
    }

    public boolean isOwnedBy(@NotNull Object candidate) {
        return origin == candidate;
    }

    public void own(@NotNull Owned item) {
        if (disposed) {
            item.dispose();
            return;
        }

        OwnedList owned = runOwned;
        if (owned == null) {
            owned = new OwnedList();
            runOwned = owned;
        }
        owned.add(item);
    }

    @Override
    public void close() {
        if (domain.isOwnerThread()) {
            dispose();
        } else {
            domain.execute(this::dispose);
        }
    }

    @Override
    void onStale() {
        domain.schedule(this);
    }

    void runScheduled() {
        if (!disposed) {
            updateIfNecessary();
        }
    }

    @Override
    void run() {
        domain.enterRun();
        try {
            disposeRunOwned();
            if (disposed) {
                return;
            }

            state = CLEAN;
            Tracker tracker = Tracker.current();
            ObserverNode previous = startTracking(tracker);
            try {
                body.run();
            } catch (PendingValue ignored) {
                // The awaited mirror is already tracked, so its first value re-runs this effect.
            } finally {
                stopTracking(tracker, previous);
            }
        } finally {
            domain.exitRun();
        }
    }

    @Override
    protected void release() {
        if (disposed) {
            return;
        }
        disposed = true;
        state = CLEAN;
        unlinkSources();
        disposeRunOwned();
    }

    private void startQueued() {
        if (!disposed) {
            run();
        }
    }

    private void disposeRunOwned() {
        OwnedList owned = runOwned;
        if (owned == null) {
            return;
        }
        try {
            owned.disposeAll();
        } catch (RuntimeException exception) {
            domain.reportError(exception);
        }
    }
}
