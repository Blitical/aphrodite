package dev.blitical.aphrodite.core.reactive;

import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.NotNull;

/// A test domain owned by its own thread, which runs queued tasks **like a region thread**.
final class ThreadedDomain extends ReactiveDomain implements AutoCloseable {

    final @NotNull List<Throwable> errors = new CopyOnWriteArrayList<>();
    private final @NotNull BlockingQueue<Runnable> tasks = new LinkedBlockingQueue<>();
    private final @NotNull Thread owner;
    private volatile boolean running = true;

    ThreadedDomain(@NotNull String name) {
        owner = Thread.ofPlatform().name(name).daemon().start(this::loop);
    }

    @Override
    public boolean isOwnerThread() {
        return Thread.currentThread() == owner;
    }

    @Override
    protected boolean submit(@NotNull Runnable task) {
        return running && tasks.add(task);
    }

    @Override
    protected void reportError(@NotNull Throwable error) {
        errors.add(error);
    }

    /// Runs `action` on the owning thread and **waits** for its result.
    <T> T call(@NotNull Callable<T> action) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        tasks.add(() -> {
            try {
                result.complete(action.call());
            } catch (Throwable throwable) {
                result.completeExceptionally(throwable);
            }
        });
        return result.get(2, TimeUnit.SECONDS);
    }

    /// Checks `condition` on the owning thread, again and again, **until it holds**.
    void await(@NotNull BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (!call(condition::getAsBoolean)) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Condition not reached on " + owner.getName());
            }
            Thread.sleep(1);
        }
    }

    @Override
    public void close() {
        running = false;
        owner.interrupt();
    }

    private void loop() {
        while (running) {
            try {
                tasks.take().run();
            } catch (InterruptedException interrupted) {
                return;
            } catch (Throwable throwable) {
                errors.add(throwable);
            }
        }
    }
}
