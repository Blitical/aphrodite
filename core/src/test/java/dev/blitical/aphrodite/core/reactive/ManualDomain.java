package dev.blitical.aphrodite.core.reactive;

import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.jetbrains.annotations.NotNull;

/// A test domain owned by the thread that created it. Its tasks **only run when the test drains them**.
final class ManualDomain extends ReactiveDomain {

    private static final int MAX_DRAINED_TASKS = 10_000;

    final @NotNull List<Throwable> errors = new CopyOnWriteArrayList<>();
    final @NotNull AtomicInteger submitted = new AtomicInteger();
    private final @NotNull Thread owner = Thread.currentThread();
    private final @NotNull Queue<Runnable> tasks = new ConcurrentLinkedQueue<>();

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

    void drain() {
        int drained = 0;
        for (Runnable task = tasks.poll(); task != null; task = tasks.poll()) {
            if (++drained > MAX_DRAINED_TASKS) {
                throw new IllegalStateException("The domain never became idle");
            }
            task.run();
        }
    }
}
