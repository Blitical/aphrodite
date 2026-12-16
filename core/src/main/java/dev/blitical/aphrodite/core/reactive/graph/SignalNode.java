package dev.blitical.aphrodite.core.reactive.graph;

import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.UnaryOperator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A writable source that keeps two copies of its value.
///
/// - [#value]: the owning thread's copy, read on the **hot path**.
/// - [#shared]: the same value stamped with its version, **published for any thread** (untracked and cross-domain
///   reads).
public final class SignalNode<T> extends ReactiveNode implements MutableSignal<T>, SharedSource<T> {

    private final @NotNull BiPredicate<? super T, ? super T> equality;
    private @NotNull T value;
    private volatile @NotNull Published<T> shared;
    private @Nullable Signal<T> readOnlyView;

    public SignalNode(@NotNull ReactiveDomain domain, @NotNull T initial,
            @NotNull BiPredicate<? super T, ? super T> equality) {
        super(domain);
        this.value = Objects.requireNonNull(initial, "initial");
        this.shared = new Published<>(initial, version);
        this.equality = Objects.requireNonNull(equality, "equality");
    }

    @Override
    public @NotNull T get() {
        ObserverNode observer = Tracker.currentObserver();
        if (observer == null) {
            return shared.value();
        }
        if (observer.domain != domain) {
            return observer.domain.mirrorOf(this).readBy(observer);
        }
        observer.track(this);
        return value;
    }

    @Override
    public @NotNull T peek() {
        return shared.value();
    }

    @Override
    public void set(@NotNull T next) {
        Objects.requireNonNull(next, "next");
        if (domain.isOwnerThread()) {
            write(next);
        } else {
            domain.execute(() -> write(next));
        }
    }

    @Override
    public void update(@NotNull UnaryOperator<T> updater) {
        Objects.requireNonNull(updater, "updater");
        if (domain.isOwnerThread()) {
            write(updater.apply(value));
        } else {
            domain.execute(() -> write(updater.apply(value)));
        }
    }

    @Override
    public @NotNull Signal<T> readOnly() {
        Signal<T> view = readOnlyView;
        if (view == null) {
            view = new ReadOnlySignal<>(this);
            readOnlyView = view;
        }
        return view;
    }

    @Override
    public @NotNull ReactiveDomain sourceDomain() {
        return domain;
    }

    @Override
    public @NotNull Published<T> published() {
        return shared;
    }

    @Override
    public int version() {
        return version;
    }

    private void write(@NotNull T next) {
        Objects.requireNonNull(next, "updated value");
        if (equality.test(value, next)) {
            return;
        }

        value = next;
        version++;
        shared = new Published<>(next, version);
        for (int index = 0; index < observerCount; index++) {
            observers[index].mark(ObserverNode.DIRTY);
        }
    }

    @Override
    protected void release() {
    }
}
