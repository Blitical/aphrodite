package dev.blitical.aphrodite.core.reactive;

import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.reactive.time.Timer;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A test domain owned by the thread that created it.
///
/// - Its tasks **only run when the test drains them**.
/// - Delayed tasks follow a manual tick clock that only moves with [#advance(long)].
public final class ManualDomain extends ReactiveDomain {

    private static final int MAX_DRAINED_TASKS = 10_000;

    public final @NotNull List<Throwable> errors = new CopyOnWriteArrayList<>();
    final @NotNull AtomicInteger submitted = new AtomicInteger();
    private final @NotNull Thread owner = Thread.currentThread();
    private final @NotNull Queue<Runnable> tasks = new ConcurrentLinkedQueue<>();
    private final @NotNull List<Delayed> delayed = new ArrayList<>();
    private long tick;

    @Override
    public boolean isOwnerThread() {
        return Thread.currentThread() == owner;
    }

    @Override
    protected boolean submit(@NotNull Runnable task) {
        submitted.incrementAndGet();
        tasks.add(task);
        return true;
    }

    @Override
    protected @Nullable Timer submitLater(@NotNull Runnable task, long delayTicks) {
        Delayed entry = new Delayed(tick + delayTicks, task);
        delayed.add(entry);
        return () -> entry.cancelled = true;
    }

    @Override
    protected void reportError(@NotNull Throwable error) {
        errors.add(error);
    }

    int queued() {
        return tasks.size();
    }

    void runOne() {
        Runnable task = tasks.poll();
        if (task != null) {
            task.run();
        }
    }

    public void drain() {
        int drained = 0;
        for (Runnable task = tasks.poll(); task != null; task = tasks.poll()) {
            if (++drained > MAX_DRAINED_TASKS) {
                throw new IllegalStateException("The domain never became idle");
            }
            task.run();
        }
    }

    /// Moves the clock forward one tick at a time, running due delayed tasks and draining after each tick.
    public void advance(long ticks) {
        drain();
        for (long step = 0; step < ticks; step++) {
            tick++;
            List<Delayed> due = new ArrayList<>();
            delayed.removeIf(entry -> {
                boolean ready = entry.cancelled || entry.dueTick <= tick;
                if (ready && !entry.cancelled) {
                    due.add(entry);
                }
                return ready;
            });
            due.forEach(entry -> entry.task.run());
            drain();
        }
    }

    public int pendingTimers() {
        return (int) delayed.stream().filter(entry -> !entry.cancelled).count();
    }

    private static final class Delayed {

        private final long dueTick;
        private final @NotNull Runnable task;
        private boolean cancelled;

        private Delayed(long dueTick, @NotNull Runnable task) {
            this.dueTick = dueTick;
            this.task = task;
        }
    }
}
