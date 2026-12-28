package dev.blitical.aphrodite.element;

import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.reactive.ContextKey;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.Effect;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Resource;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.reactive.time.Flash;
import dev.blitical.aphrodite.reactive.time.FlashPattern;
import dev.blitical.aphrodite.reactive.time.Scheduled;
import dev.blitical.aphrodite.reactive.time.Timer;
import java.time.Clock;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A render context for **one branch** of an element that switches what it shows, like [Await].
///
/// - Its state lives in a child scope, so closing the branch closes everything it created, and its context values
///   stay its own.
/// - Its event handlers are subscribed on the parent context, and **go quiet once the branch closes**.
final class BranchContext implements RenderContext {

    private final @NotNull RenderContext parent;
    private final @NotNull Scope scope;

    BranchContext(@NotNull RenderContext parent, @NotNull Scope scope) {
        this.parent = Objects.requireNonNull(parent, "parent");
        this.scope = Objects.requireNonNull(scope, "scope");
    }

    @Override
    public @NotNull Player viewer() {
        return parent.viewer();
    }

    @Override
    public <E> void on(@NotNull Class<E> type, @NotNull ListenOptions options,
            @NotNull DeliveryHandler<? super E> handler) {
        Objects.requireNonNull(handler, "handler");
        parent.on(type, options, (event, delivery) -> scope.isClosed()
                ? Propagation.PASS
                : handler.handle(event, delivery));
    }

    @Override
    public <T> @NotNull MutableSignal<T> signal(@NotNull T initial) {
        return scope.signal(initial);
    }

    @Override
    public <T> @NotNull MutableSignal<T> signal(@NotNull T initial,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        return scope.signal(initial, equality);
    }

    @Override
    public <T> @NotNull Signal<T> computed(@NotNull Supplier<? extends T> computation) {
        return scope.computed(computation);
    }

    @Override
    public <T> @NotNull Signal<T> computed(@NotNull Supplier<? extends T> computation,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        return scope.computed(computation, equality);
    }

    @Override
    public @NotNull Effect effect(@NotNull Runnable body) {
        return scope.effect(body);
    }

    @Override
    public void onCleanup(@NotNull Runnable cleanup) {
        scope.onCleanup(cleanup);
    }

    @Override
    public @NotNull Scope child() {
        return scope.child();
    }

    @Override
    public <T> void provide(@NotNull ContextKey<T> key, @NotNull T provided) {
        scope.provide(key, provided);
    }

    @Override
    public <T> @NotNull T use(@NotNull ContextKey<T> key) {
        return scope.use(key);
    }

    @Override
    public <T> @Nullable T find(@NotNull ContextKey<T> key) {
        return scope.find(key);
    }

    @Override
    public <T> @NotNull Signal<Resource<T>> resource(@NotNull Supplier<CompletableFuture<T>> loader) {
        return scope.resource(loader);
    }

    @Override
    public @NotNull Timer timeout(long ticks, @NotNull Runnable task) {
        return scope.timeout(ticks, task);
    }

    @Override
    public @NotNull Timer interval(long ticks, @NotNull Runnable task) {
        return scope.interval(ticks, task);
    }

    @Override
    public @NotNull Timer interval(long ticks, @NotNull Consumer<? super Timer> task) {
        return scope.interval(ticks, task);
    }

    @Override
    public <T> @NotNull Flash<T> flash(long ticks) {
        return scope.flash(ticks);
    }

    @Override
    public <T> @NotNull Flash<T> flash(@NotNull FlashPattern pattern) {
        return scope.flash(pattern);
    }

    @Override
    public <T> @NotNull Signal<T> scheduled(@NotNull Supplier<? extends Scheduled<? extends T>> evaluator,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        return scope.scheduled(evaluator, equality);
    }

    @Override
    public <T> @NotNull Signal<T> scheduled(@NotNull Supplier<? extends Scheduled<? extends T>> evaluator,
            @NotNull BiPredicate<? super T, ? super T> equality, @NotNull Clock clock) {
        return scope.scheduled(evaluator, equality, clock);
    }

    @Override
    public <T> @NotNull Signal<T> poll(long ticks, @NotNull Supplier<? extends T> sampler) {
        return scope.poll(ticks, sampler);
    }

    @Override
    public <T> @NotNull Signal<T> poll(long ticks, @NotNull Supplier<? extends T> sampler,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        return scope.poll(ticks, sampler, equality);
    }

    @Override
    public void untracked(@NotNull Runnable action) {
        scope.untracked(action);
    }

    @Override
    public @NotNull Domain domain() {
        return scope.domain();
    }

    @Override
    public void close() {
        scope.close();
    }

    @Override
    public boolean isClosed() {
        return scope.isClosed();
    }
}
