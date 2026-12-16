package dev.blitical.aphrodite.core.reactive;

import dev.blitical.aphrodite.core.reactive.graph.ComputedNode;
import dev.blitical.aphrodite.core.reactive.graph.EffectNode;
import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.core.reactive.graph.SignalNode;
import dev.blitical.aphrodite.core.reactive.graph.Tracker;
import dev.blitical.aphrodite.core.reactive.owner.CleanupEntry;
import dev.blitical.aphrodite.core.reactive.owner.Owned;
import dev.blitical.aphrodite.core.reactive.owner.OwnedList;
import dev.blitical.aphrodite.reactive.ContextKey;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.Effect;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Resource;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ReactiveScope extends Owned implements Scope {

    private final @NotNull ReactiveDomain domain;
    private final @Nullable ReactiveScope parent;
    private final @NotNull OwnedList owned = new OwnedList();
    private @Nullable Map<ContextKey<?>, Object> context;
    private volatile boolean closing;
    private volatile boolean closed;

    private ReactiveScope(@NotNull ReactiveDomain domain, @Nullable ReactiveScope parent) {
        this.domain = Objects.requireNonNull(domain, "domain");
        this.parent = parent;
    }

    public static @NotNull ReactiveScope root(@NotNull ReactiveDomain domain) {
        ReactiveScope scope = new ReactiveScope(domain, null);
        domain.registerRoot(scope);
        return scope;
    }

    @Override
    public <T> @NotNull MutableSignal<T> signal(@NotNull T initial) {
        return signal(initial, Objects::equals);
    }

    @Override
    public <T> @NotNull MutableSignal<T> signal(@NotNull T initial,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        ensureOpen();
        return new SignalNode<>(domain, initial, equality);
    }

    @Override
    public <T> @NotNull Signal<T> computed(@NotNull Supplier<? extends T> computation) {
        return computed(computation, Objects::equals);
    }

    @Override
    public <T> @NotNull Signal<T> computed(@NotNull Supplier<? extends T> computation,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        ensureOpen();
        ComputedNode<T> node = new ComputedNode<>(domain, computation, equality);
        own(node);
        return node;
    }

    @Override
    public @NotNull Effect effect(@NotNull Runnable body) {
        ensureOpen();
        EffectNode node = new EffectNode(domain, body, this);
        own(node);
        node.start();
        return node;
    }

    @Override
    public void onCleanup(@NotNull Runnable cleanup) {
        ensureOpen();
        own(new CleanupEntry(cleanup));
    }

    @Override
    public @NotNull Scope child() {
        ensureOpen();
        ReactiveScope child = new ReactiveScope(domain, this);
        own(child);
        return child;
    }

    @Override
    public <T> void provide(@NotNull ContextKey<T> key, @NotNull T value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        ensureOwnerThread();
        ensureOpen();

        Map<ContextKey<?>, Object> values = context;
        if (values == null) {
            values = new HashMap<>(4);
            context = values;
        }
        values.put(key, key.type().cast(value));
    }

    @Override
    public <T> @NotNull T use(@NotNull ContextKey<T> key) {
        T found = find(key);
        if (found == null) {
            throw new NoSuchElementException("No value is provided for " + key + " in this scope or its parents");
        }
        return found;
    }

    @Override
    public <T> @Nullable T find(@NotNull ContextKey<T> key) {
        Objects.requireNonNull(key, "key");
        ensureOwnerThread();
        for (ReactiveScope scope = this; scope != null; scope = scope.parent) {
            Map<ContextKey<?>, Object> values = scope.context;
            Object found = values == null ? null : values.get(key);
            if (found != null) {
                return key.type().cast(found);
            }
        }
        return null;
    }

    @Override
    public <T> @NotNull Signal<Resource<T>> resource(@NotNull Supplier<CompletableFuture<T>> loader) {
        ensureOpen();
        SignalNode<Resource<T>> state = new SignalNode<>(domain, Resource.loading(), Objects::equals);
        effect(new ResourceLoader<>(this, state, loader));
        return state.readOnly();
    }

    @Override
    public @NotNull Domain domain() {
        return domain;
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
    public boolean isClosed() {
        return closed;
    }

    @Override
    protected void release() {
        if (closing) {
            return;
        }
        closing = true;
        try {
            owned.disposeAll();
        } finally {
            context = null;
            closed = true;
        }
    }

    private void own(@NotNull Owned item) {
        if (domain.isOwnerThread()) {
            attach(item);
        } else {
            domain.execute(() -> attach(item));
        }
    }

    private void attach(@NotNull Owned item) {
        if (closing) {
            item.dispose();
            return;
        }

        if (Tracker.currentObserver() instanceof EffectNode running && running.isOwnedBy(this)) {
            running.own(item);
        } else {
            owned.add(item);
        }
    }

    private void ensureOwnerThread() {
        if (!domain.isOwnerThread()) {
            throw new IllegalStateException("Scope context can only be used on the owning thread of " + domain);
        }
    }

    private void ensureOpen() {
        if (closing) {
            throw new IllegalStateException("This scope is closed");
        }
    }
}
