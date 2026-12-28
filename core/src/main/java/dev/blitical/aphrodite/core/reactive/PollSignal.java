package dev.blitical.aphrodite.core.reactive;

import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.core.reactive.graph.SignalNode;
import dev.blitical.aphrodite.core.reactive.graph.Tracker;
import dev.blitical.aphrodite.core.reactive.owner.Owned;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.reactive.time.Timer;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A signal that samples `sampler` on a fixed tick cadence on the owning thread.
///
/// - `sampler` always runs untracked, so reading a signal inside it does not cause off-cadence sampling.
/// - In default `toString()` mode, the rendered string is snapshotted on each sample so in-place mutations (such as a
///   live `List`) are detected while distinct objects with identical `toString()` output do not trigger updates.
/// - If `sampler` throws, the last good value is preserved and the error is reported once per consecutive failure
///   streak via [ReactiveDomain#report(Throwable)].
final class PollSignal<T> extends Owned implements Signal<T> {

    private final @NotNull ReactiveDomain domain;
    private final long periodTicks;
    private final @NotNull Supplier<? extends T> sampler;
    private final @Nullable BiPredicate<? super T, ? super T> customEquality;
    private final @NotNull Runnable tick = this::tick;
    private volatile @Nullable SignalNode<T> state;
    private @Nullable String lastRendered;
    private @Nullable Timer pending;
    private boolean failing;
    private boolean released;

    PollSignal(@NotNull ReactiveDomain domain, long periodTicks, @NotNull Supplier<? extends T> sampler,
            @Nullable BiPredicate<? super T, ? super T> customEquality) {
        this.domain = Objects.requireNonNull(domain, "domain");
        this.periodTicks = periodTicks;
        this.sampler = Objects.requireNonNull(sampler, "sampler");
        this.customEquality = customEquality;
    }

    /// Takes the initial sample and starts the repeating timer. Must run on the owning thread.
    void start() {
        if (released) {
            return;
        }
        sampleOnce();
        if (!released) {
            pending = domain.executeLater(periodTicks, tick);
        }
    }

    @Override
    public @NotNull T get() {
        SignalNode<T> node = state;
        if (node == null) {
            throw new IllegalStateException("This polled signal has not taken its first sample on its owning thread yet");
        }
        return node.get();
    }

    @Override
    public @NotNull T peek() {
        SignalNode<T> node = state;
        if (node == null) {
            throw new IllegalStateException("This polled signal has not taken its first sample on its owning thread yet");
        }
        return node.peek();
    }

    @Override
    protected void release() {
        released = true;
        Timer scheduled = pending;
        pending = null;
        if (scheduled != null) {
            scheduled.close();
        }
    }

    private void tick() {
        pending = null;
        if (released) {
            return;
        }
        pending = domain.executeLater(periodTicks, tick);
        sampleOnce();
    }

    private void sampleOnce() {
        @SuppressWarnings("unchecked")
        T[] holder = (T[]) new Object[1];
        try {
            Tracker.runUntracked(() -> holder[0] = Objects.requireNonNull(sampler.get(),
                    "A poll sampler returned null"));
        } catch (VirtualMachineError error) {
            throw error;
        } catch (Throwable throwable) {
            if (!failing) {
                failing = true;
                domain.report(throwable);
            }
            return;
        }

        failing = false;
        T next = holder[0];
        SignalNode<T> node = state;
        if (node == null) {
            if (customEquality == null) {
                lastRendered = Objects.toString(next);
                // Deduplication is handled by comparing against the snapshotted lastRendered string, so SignalNode
                // propagates whenever PollSignal decides the rendered representation changed (including in-place
                // mutations of the same object reference).
                state = new SignalNode<>(domain, next, (a, b) -> false);
            } else {
                state = new SignalNode<>(domain, next, customEquality);
            }
            return;
        }

        if (customEquality == null) {
            String rendered = Objects.toString(next);
            if (Objects.equals(lastRendered, rendered)) {
                return;
            }
            lastRendered = rendered;
        }
        node.set(next);
    }
}
