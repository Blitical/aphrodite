package dev.blitical.aphrodite.core.reactive;

import dev.blitical.aphrodite.core.reactive.graph.PendingValue;
import dev.blitical.aphrodite.core.reactive.graph.SignalNode;
import dev.blitical.aphrodite.reactive.Resource;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The effect body behind [Scope#resource(Supplier)].
///
/// - Each run starts a new load and bumps a generation number in a cleanup.
/// - A loader that throws, or returns null, fails the load instead of the effect.
/// - Results of **superseded loads**, or of loads finishing **after the scope closed**, are dropped on the owning
///   thread before they're written.
final class ResourceLoader<T> implements Runnable {

    private final @NotNull Scope scope;
    private final @NotNull SignalNode<Resource<T>> state;
    private final @NotNull Supplier<CompletableFuture<T>> loader;
    private final @NotNull Runnable invalidate = this::invalidate;
    private int generation;

    ResourceLoader(@NotNull Scope scope, @NotNull SignalNode<Resource<T>> state,
            @NotNull Supplier<CompletableFuture<T>> loader) {
        this.scope = Objects.requireNonNull(scope, "scope");
        this.state = Objects.requireNonNull(state, "state");
        this.loader = Objects.requireNonNull(loader, "loader");
    }

    @Override
    public void run() {
        int token = generation;
        scope.onCleanup(invalidate);
        state.set(Resource.loading());

        CompletableFuture<T> future;
        try {
            future = loader.get();
        } catch (PendingValue waiting) {
            throw waiting;
        } catch (RuntimeException failure) {
            state.set(new Resource.Failed<>(failure));
            return;
        }
        if (future == null) {
            state.set(new Resource.Failed<>(new NullPointerException("The resource loader returned null")));
            return;
        }
        future.whenComplete((result, error) -> deliver(token, result, error));
    }

    private void deliver(int token, @Nullable T result, @Nullable Throwable error) {
        Resource<T> outcome = outcome(result, error);
        if (scope.domain().isOwnerThread()) {
            apply(token, outcome);
        } else {
            scope.domain().execute(() -> apply(token, outcome));
        }
    }

    private void apply(int token, @NotNull Resource<T> outcome) {
        if (token == generation) {
            state.set(outcome);
        }
    }

    private void invalidate() {
        generation++;
    }

    private static <T> @NotNull Resource<T> outcome(@Nullable T result, @Nullable Throwable error) {
        if (error != null) {
            Throwable cause = error instanceof CompletionException && error.getCause() != null
                    ? error.getCause()
                    : error;
            return new Resource.Failed<>(cause);
        }
        if (result == null) {
            return new Resource.Failed<>(new NullPointerException("The resource future completed with null"));
        }
        return new Resource.Ready<>(result);
    }
}
