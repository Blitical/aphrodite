package dev.blitical.aphrodite.layout.modifier;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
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

/// A [Canvas] that hands every call to another canvas. Modifiers override the calls they change.
abstract class ForwardingCanvas<C> implements Canvas<C> {

    protected final @NotNull Canvas<C> delegate;

    ForwardingCanvas(@NotNull Canvas<C> delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public int width() {
        return delegate.width();
    }

    @Override
    public int height() {
        return delegate.height();
    }

    @Override
    public @NotNull C pass() {
        return delegate.pass();
    }

    @Override
    public @NotNull LayerHandle set(int x, int y, @NotNull Element<C> element, int z) {
        return delegate.set(x, y, element, z);
    }

    @Override
    public @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position, @NotNull Area area, int z) {
        return delegate.pane(pane, position, area, z);
    }

    @Override
    public @NotNull Player viewer() {
        return delegate.viewer();
    }

    @Override
    public <E> void on(@NotNull Class<E> type, @NotNull ListenOptions options,
            @NotNull DeliveryHandler<? super E> handler) {
        delegate.on(type, options, handler);
    }

    @Override
    public <T> @NotNull MutableSignal<T> signal(@NotNull T initial) {
        return delegate.signal(initial);
    }

    @Override
    public <T> @NotNull MutableSignal<T> signal(@NotNull T initial,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        return delegate.signal(initial, equality);
    }

    @Override
    public <T> @NotNull Signal<T> computed(@NotNull Supplier<? extends T> computation) {
        return delegate.computed(computation);
    }

    @Override
    public <T> @NotNull Signal<T> computed(@NotNull Supplier<? extends T> computation,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        return delegate.computed(computation, equality);
    }

    @Override
    public @NotNull Effect effect(@NotNull Runnable body) {
        return delegate.effect(body);
    }

    @Override
    public void onCleanup(@NotNull Runnable cleanup) {
        delegate.onCleanup(cleanup);
    }

    @Override
    public @NotNull Scope child() {
        return delegate.child();
    }

    @Override
    public <T> void provide(@NotNull ContextKey<T> key, @NotNull T provided) {
        delegate.provide(key, provided);
    }

    @Override
    public <T> @NotNull T use(@NotNull ContextKey<T> key) {
        return delegate.use(key);
    }

    @Override
    public <T> @Nullable T find(@NotNull ContextKey<T> key) {
        return delegate.find(key);
    }

    @Override
    public <T> @NotNull Signal<Resource<T>> resource(@NotNull Supplier<CompletableFuture<T>> loader) {
        return delegate.resource(loader);
    }

    @Override
    public @NotNull Timer timeout(long ticks, @NotNull Runnable task) {
        return delegate.timeout(ticks, task);
    }

    @Override
    public @NotNull Timer interval(long ticks, @NotNull Runnable task) {
        return delegate.interval(ticks, task);
    }

    @Override
    public @NotNull Timer interval(long ticks, @NotNull Consumer<? super Timer> task) {
        return delegate.interval(ticks, task);
    }

    @Override
    public <T> @NotNull Flash<T> flash(long ticks) {
        return delegate.flash(ticks);
    }

    @Override
    public <T> @NotNull Flash<T> flash(@NotNull FlashPattern pattern) {
        return delegate.flash(pattern);
    }

    @Override
    public <T> @NotNull Signal<T> scheduled(@NotNull Supplier<? extends Scheduled<? extends T>> evaluator,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        return delegate.scheduled(evaluator, equality);
    }

    @Override
    public <T> @NotNull Signal<T> scheduled(@NotNull Supplier<? extends Scheduled<? extends T>> evaluator,
            @NotNull BiPredicate<? super T, ? super T> equality, @NotNull Clock clock) {
        return delegate.scheduled(evaluator, equality, clock);
    }

    @Override
    public <T> @NotNull Signal<T> poll(long ticks, @NotNull Supplier<? extends T> sampler) {
        return delegate.poll(ticks, sampler);
    }

    @Override
    public <T> @NotNull Signal<T> poll(long ticks, @NotNull Supplier<? extends T> sampler,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        return delegate.poll(ticks, sampler, equality);
    }

    @Override
    public void untracked(@NotNull Runnable action) {
        delegate.untracked(action);
    }

    @Override
    public @NotNull Domain domain() {
        return delegate.domain();
    }

    @Override
    public void close() {
        delegate.close();
    }

    @Override
    public boolean isClosed() {
        return delegate.isClosed();
    }

    /// Keeps the layer's position signal in step with the layer.
    protected record TrackedHandle(@NotNull LayerHandle handle, @NotNull MutableSignal<Position> at)
            implements LayerHandle {

        protected TrackedHandle {
            Objects.requireNonNull(handle, "handle");
            Objects.requireNonNull(at, "at");
        }

        @Override
        public void moveTo(int x, int y) {
            at.set(Position.of(x, y));
            handle.moveTo(x, y);
        }

        @Override
        public void z(int z) {
            handle.z(z);
        }

        @Override
        public void visible(boolean visible) {
            handle.visible(visible);
        }

        @Override
        public void visibleWhen(@NotNull Signal<Boolean> visible) {
            handle.visibleWhen(visible);
        }

        @Override
        public void remove() {
            handle.remove();
        }
    }
}
