package dev.blitical.aphrodite.core.reactive;

import dev.blitical.aphrodite.core.reactive.graph.ComputedNode;
import dev.blitical.aphrodite.core.reactive.graph.EffectNode;
import dev.blitical.aphrodite.core.reactive.graph.PauseGate;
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
import dev.blitical.aphrodite.reactive.time.Flash;
import dev.blitical.aphrodite.reactive.time.FlashPattern;
import dev.blitical.aphrodite.reactive.time.Scheduled;
import dev.blitical.aphrodite.reactive.time.Timer;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ReactiveScope extends Owned implements Scope {

    private final @NotNull ReactiveDomain domain;
    private final @Nullable ReactiveScope parent;
    private final @NotNull PauseGate gate;
    private final @NotNull OwnedList owned = new OwnedList();
    private @Nullable Map<ContextKey<?>, Object> context;
    private volatile boolean closing;
    private volatile boolean closed;

    private ReactiveScope(@NotNull ReactiveDomain domain, @Nullable ReactiveScope parent) {
        this.domain = Objects.requireNonNull(domain, "domain");
        this.parent = parent;
        this.gate = parent == null ? new PauseGate(domain) : parent.gate;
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
        EffectNode node = new EffectNode(domain, body, this, gate);
        own(node);
        node.start();
        return node;
    }

    /// Pauses and resumes the effects of this scope's whole tree, shared with its root.
    public @NotNull PauseGate gate() {
        return gate;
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
    public @NotNull Timer timeout(long ticks, @NotNull Runnable task) {
        Objects.requireNonNull(task, "task");
        return startTimer(ticks, timer -> task.run(), false);
    }

    @Override
    public @NotNull Timer interval(long ticks, @NotNull Runnable task) {
        Objects.requireNonNull(task, "task");
        return startTimer(ticks, timer -> task.run(), true);
    }

    @Override
    public @NotNull Timer interval(long ticks, @NotNull Consumer<? super Timer> task) {
        return startTimer(ticks, task, true);
    }

    @Override
    public <T> @NotNull Flash<T> flash(long ticks) {
        return flash(Flash.monostable(ticks));
    }

    @Override
    public <T> @NotNull Flash<T> flash(@NotNull FlashPattern pattern) {
        Objects.requireNonNull(pattern, "pattern");
        ensureOpen();
        FlashSignal<T> flash = new FlashSignal<>(domain, pattern);
        own(flash);
        return flash;
    }

    @Override
    public <T> @NotNull Signal<T> scheduled(@NotNull Supplier<? extends Scheduled<? extends T>> evaluator,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        Objects.requireNonNull(evaluator, "evaluator");
        Objects.requireNonNull(equality, "equality");
        ensureOpen();
        return createScheduled(evaluator, equality, () -> {
            Clock found = find(CLOCK);
            return found != null ? found : Clock.systemUTC();
        });
    }

    @Override
    public <T> @NotNull Signal<T> scheduled(@NotNull Supplier<? extends Scheduled<? extends T>> evaluator,
            @NotNull BiPredicate<? super T, ? super T> equality, @NotNull Clock clock) {
        Objects.requireNonNull(evaluator, "evaluator");
        Objects.requireNonNull(equality, "equality");
        Objects.requireNonNull(clock, "clock");
        ensureOpen();
        return createScheduled(evaluator, equality, () -> clock);
    }

    @Override
    public <T> @NotNull Signal<T> poll(long ticks, @NotNull Supplier<? extends T> sampler) {
        requirePositiveTicks(ticks);
        Objects.requireNonNull(sampler, "sampler");
        ensureOpen();
        return createPoll(ticks, sampler, null);
    }

    @Override
    public <T> @NotNull Signal<T> poll(long ticks, @NotNull Supplier<? extends T> sampler,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        requirePositiveTicks(ticks);
        Objects.requireNonNull(sampler, "sampler");
        Objects.requireNonNull(equality, "equality");
        ensureOpen();
        return createPoll(ticks, sampler, equality);
    }

    private <T> @NotNull Signal<T> createScheduled(@NotNull Supplier<? extends Scheduled<? extends T>> evaluator,
            @NotNull BiPredicate<? super T, ? super T> equality, @NotNull Supplier<Clock> clockSupplier) {
        ScheduledSignal<T> signal = new ScheduledSignal<>(domain, evaluator, equality, clockSupplier);
        if (domain.isOwnerThread()) {
            attach(signal);
            signal.prime();
        } else {
            domain.execute(() -> {
                attach(signal);
                signal.prime();
            });
        }
        return signal;
    }

    private <T> @NotNull Signal<T> createPoll(long ticks, @NotNull Supplier<? extends T> sampler,
            @Nullable BiPredicate<? super T, ? super T> customEquality) {
        PollSignal<T> signal = new PollSignal<>(domain, ticks, sampler, customEquality);
        if (domain.isOwnerThread()) {
            attach(signal);
            signal.start();
        } else {
            domain.execute(() -> {
                attach(signal);
                signal.start();
            });
        }
        return signal;
    }

    @Override
    public void untracked(@NotNull Runnable action) {
        Objects.requireNonNull(action, "action");
        ensureOwnerThread();
        Tracker.runUntracked(action);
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

    private @NotNull Timer startTimer(long ticks, @NotNull Consumer<? super Timer> task, boolean repeating) {
        Objects.requireNonNull(task, "task");
        requirePositiveTicks(ticks);
        ensureOpen();

        ScopeTimer timer = new ScopeTimer(domain, task, ticks, repeating);
        if (domain.isOwnerThread()) {
            attach(timer);
            timer.start();
        } else {
            domain.execute(() -> {
                attach(timer);
                timer.start();
            });
        }
        return timer;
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

    private static void requirePositiveTicks(long ticks) {
        if (ticks < 1) {
            throw new IllegalArgumentException("ticks must be at least 1, got " + ticks);
        }
    }

    private void ensureOpen() {
        if (closing) {
            throw new IllegalStateException("This scope is closed");
        }
    }
}
