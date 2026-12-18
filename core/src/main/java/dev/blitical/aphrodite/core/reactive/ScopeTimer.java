package dev.blitical.aphrodite.core.reactive;

import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.core.reactive.owner.Owned;
import dev.blitical.aphrodite.reactive.time.Timer;
import java.util.Objects;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A timeout or interval owned by a scope.
///
/// - An interval schedules its next run **before** running the task, so a throwing task keeps its rhythm.
/// - All state is owning-thread only. [#close()] from another thread is queued.
final class ScopeTimer extends Owned implements Timer {

    private final @NotNull ReactiveDomain domain;
    private final @NotNull Consumer<? super Timer> task;
    private final @NotNull Runnable fire = this::fire;
    private final long delayTicks;
    private final boolean repeating;
    private @Nullable Timer pending;
    private boolean stopped;

    /// @param task gets this timer, so it can stop itself
    ScopeTimer(@NotNull ReactiveDomain domain, @NotNull Consumer<? super Timer> task, long delayTicks,
            boolean repeating) {
        this.domain = Objects.requireNonNull(domain, "domain");
        this.task = Objects.requireNonNull(task, "task");
        this.delayTicks = delayTicks;
        this.repeating = repeating;
    }

    void start() {
        if (!stopped) {
            pending = domain.executeLater(delayTicks, fire);
        }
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
    protected void release() {
        stopped = true;
        Timer scheduled = pending;
        pending = null;
        if (scheduled != null) {
            scheduled.close();
        }
    }

    private void fire() {
        if (stopped) {
            return;
        }
        if (repeating) {
            start();
        } else {
            pending = null;
            dispose();
        }

        try {
            task.accept(this);
        } catch (VirtualMachineError error) {
            throw error;
        } catch (Throwable throwable) {
            domain.report(throwable);
        }
    }
}
