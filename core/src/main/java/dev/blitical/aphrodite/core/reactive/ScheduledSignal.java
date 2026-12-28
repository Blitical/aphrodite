package dev.blitical.aphrodite.core.reactive;

import dev.blitical.aphrodite.core.reactive.graph.ComputedNode;
import dev.blitical.aphrodite.core.reactive.graph.PendingValue;
import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.core.reactive.graph.SignalNode;
import dev.blitical.aphrodite.core.reactive.graph.Tracker;
import dev.blitical.aphrodite.core.reactive.owner.Owned;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.reactive.time.Scheduled;
import dev.blitical.aphrodite.reactive.time.Timer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A self-scheduled signal backed by a [ComputedNode] and a deadline-tracked domain [Timer].
///
/// - Each evaluation tracks its reactive dependencies and computes a wall-clock deadline from
///   [Scheduled#nextUpdateIn()].
/// - Long sleeps use proportional chunking (a quarter of the remaining estimated ticks, capped at [#MAX_SLEEP_TICKS])
///   and adapt to observed `msPerTick`, minimizing scheduler wake-ups for long intervals while keeping countdowns
///   accurate even under sustained 5–10 TPS lag.
/// - If the evaluator throws a non-[PendingValue] exception, a retry timer with exponential backoff is armed so the
///   signal can recover automatically once the error clears.
/// - While paused or unobserved, no redundant evaluations run; reading the signal later recomputes against current
///   state and resumes scheduling.
final class ScheduledSignal<T> extends Owned implements Signal<T> {

    private static final long NOMINAL_MILLIS_PER_TICK = 50L;
    private static final long MAX_ESTIMATED_MILLIS_PER_TICK = 1_000L;
    private static final long DIRECT_SLEEP_THRESHOLD_TICKS = 20L;
    private static final long MAX_SLEEP_TICKS = 1_200L;
    private static final long INITIAL_RETRY_TICKS = 20L;
    private static final long MAX_RETRY_TICKS = 1_200L;

    private final @NotNull ReactiveDomain domain;
    private final @NotNull Supplier<Clock> clockSupplier;
    private final @NotNull SignalNode<Long> pulse;
    private final @NotNull ComputedNode<T> computed;
    private final @NotNull Runnable fire = this::fire;
    private final @NotNull Runnable retry = this::retry;
    private @Nullable Timer pending;
    private @Nullable Instant deadline;
    private @Nullable Instant armedAt;
    private long armedTicks;
    private long estimatedMsPerTick = NOMINAL_MILLIS_PER_TICK;
    private long retryDelayTicks = INITIAL_RETRY_TICKS;
    private long pulseCount;
    private boolean released;

    ScheduledSignal(@NotNull ReactiveDomain domain, @NotNull Supplier<? extends Scheduled<? extends T>> evaluator,
            @NotNull BiPredicate<? super T, ? super T> equality, @NotNull Supplier<Clock> clockSupplier) {
        this.domain = Objects.requireNonNull(domain, "domain");
        this.clockSupplier = Objects.requireNonNull(clockSupplier, "clockSupplier");
        Objects.requireNonNull(evaluator, "evaluator");
        Objects.requireNonNull(equality, "equality");
        this.pulse = new SignalNode<>(domain, 0L, Objects::equals);
        this.computed = new ComputedNode<>(domain, () -> evaluate(evaluator), equality);
    }

    /// Evaluates once on the owning thread so the initial value is published for cross-thread peeks and the first timer
    /// is armed. Must run on the owning thread.
    void prime() {
        if (released) {
            return;
        }
        Tracker.runUntracked(() -> {
            try {
                computed.peek();
            } catch (RuntimeException ignored) {
                // Any real failure is cached by ComputedNode (with a retry timer armed) and surfaced on read.
                // PendingValue leaves the node dirty until a reader observes it after the cross-domain mirror arrives.
            }
        });
    }

    @Override
    public @NotNull T get() {
        return computed.get();
    }

    @Override
    public @NotNull T peek() {
        return computed.peek();
    }

    @Override
    protected void release() {
        released = true;
        cancelPending();
        computed.dispose();
    }

    private @NotNull T evaluate(@NotNull Supplier<? extends Scheduled<? extends T>> evaluator) {
        pulse.get();
        cancelPending();

        Scheduled<? extends T> result;
        try {
            result = Objects.requireNonNull(evaluator.get(), "A scheduled signal evaluator returned null");
        } catch (PendingValue waiting) {
            throw waiting;
        } catch (RuntimeException failure) {
            armRetry();
            throw failure;
        }

        retryDelayTicks = INITIAL_RETRY_TICKS;
        Duration next = result.nextUpdateIn();
        if (!released && next != null) {
            Instant now = clockSupplier.get().instant();
            deadline = safePlus(now, next);
            armSleep(now, next);
        }
        return result.value();
    }

    private void fire() {
        pending = null;
        if (released) {
            return;
        }

        Instant now = clockSupplier.get().instant();
        updateTickEstimate(now);

        Instant targetDeadline = deadline;
        if (targetDeadline != null && now.isBefore(targetDeadline)) {
            armSleep(now, Duration.between(now, targetDeadline));
            return;
        }

        deadline = null;
        pulse.set(++pulseCount);
    }

    private void retry() {
        pending = null;
        if (released) {
            return;
        }
        pulse.set(++pulseCount);
    }

    private void armSleep(@NotNull Instant now, @NotNull Duration remaining) {
        long delayTicks = toDelayTicks(remaining, estimatedMsPerTick);
        armedAt = now;
        armedTicks = delayTicks;
        pending = domain.executeLater(delayTicks, fire);
    }

    private void armRetry() {
        if (released) {
            return;
        }
        long delay = retryDelayTicks;
        retryDelayTicks = Math.min(MAX_RETRY_TICKS, delay * 2L);
        pending = domain.executeLater(delay, retry);
    }

    private void updateTickEstimate(@NotNull Instant now) {
        Instant started = armedAt;
        long ticks = armedTicks;
        armedAt = null;
        armedTicks = 0;
        if (started == null || ticks <= 0) {
            return;
        }
        long elapsedMs = Duration.between(started, now).toMillis();
        if (elapsedMs > 0) {
            estimatedMsPerTick = Math.clamp(elapsedMs / ticks, NOMINAL_MILLIS_PER_TICK, MAX_ESTIMATED_MILLIS_PER_TICK);
        }
    }

    private void cancelPending() {
        Timer scheduled = pending;
        pending = null;
        deadline = null;
        armedAt = null;
        armedTicks = 0;
        if (scheduled != null) {
            scheduled.close();
        }
    }

    private static @NotNull Instant safePlus(@NotNull Instant base, @NotNull Duration delta) {
        try {
            return base.plus(delta);
        } catch (ArithmeticException overflow) {
            return Instant.MAX;
        }
    }

    private static long toDelayTicks(@NotNull Duration delay, long msPerTick) {
        if (delay.getSeconds() >= MAX_SLEEP_TICKS * 4L) {
            return MAX_SLEEP_TICKS;
        }
        long millis = delay.toMillis();
        if (millis <= 0) {
            return 1L;
        }
        long remainingTicks = (millis + msPerTick - 1L) / msPerTick;
        if (remainingTicks <= DIRECT_SLEEP_THRESHOLD_TICKS) {
            return Math.max(1L, remainingTicks);
        }
        // Sleep a quarter of the remaining ticks (min 20, max 1200) so long intervals wake up at most once per minute
        // at 20 TPS while still absorbing sudden drops down to 5 TPS without overshooting the deadline.
        long chunk = remainingTicks / 4L;
        return Math.clamp(chunk, DIRECT_SLEEP_THRESHOLD_TICKS, MAX_SLEEP_TICKS);
    }
}
