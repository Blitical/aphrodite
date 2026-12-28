package dev.blitical.aphrodite.reactive.time;

import java.time.Duration;
import java.util.Objects;
import java.util.function.Function;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One evaluation of a self-scheduled signal: its current **value**, plus **how long to wait** before evaluating again.
///
/// - Return [#of(Object, Duration)] to schedule another evaluation after `nextUpdateIn`.
/// - Return [#terminal(Object)] when the value will not change again unless a tracked dependency changes.
/// - A zero `nextUpdateIn` schedules on the next game tick.
///
/// @param value the current signal value (never null)
/// @param nextUpdateIn how long to wait before re-evaluating, or `null` to stop scheduling
public record Scheduled<T>(@NotNull T value, @Nullable Duration nextUpdateIn) {

    public Scheduled {
        Objects.requireNonNull(value, "value");
        if (nextUpdateIn != null && nextUpdateIn.isNegative()) {
            throw new IllegalArgumentException("nextUpdateIn can't be negative, got " + nextUpdateIn);
        }
    }

    /// A value that should be re-evaluated after `nextUpdateIn`.
    ///
    /// @throws IllegalArgumentException if `nextUpdateIn` is negative
    public static <T> @NotNull Scheduled<T> of(@NotNull T value, @NotNull Duration nextUpdateIn) {
        Objects.requireNonNull(nextUpdateIn, "nextUpdateIn");
        return new Scheduled<>(value, nextUpdateIn);
    }

    /// A final value that needs **no further scheduled updates** (until a tracked dependency changes).
    public static <T> @NotNull Scheduled<T> terminal(@NotNull T value) {
        return new Scheduled<>(value, null);
    }

    /// Whether this result stops scheduling further updates.
    public boolean isTerminal() {
        return nextUpdateIn == null;
    }

    /// Transforms the value while keeping the same [#nextUpdateIn()] delay.
    public <R> @NotNull Scheduled<R> map(@NotNull Function<? super T, ? extends R> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return new Scheduled<>(mapper.apply(value), nextUpdateIn);
    }
}
