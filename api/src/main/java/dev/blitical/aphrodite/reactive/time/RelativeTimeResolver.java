package dev.blitical.aphrodite.reactive.time;

import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import org.jetbrains.annotations.NotNull;

/// Pure logic that turns `(now, target)` into a display value and **when to check again**.
///
/// - Use [RelativeTimeFormat] for declarative customization without writing your own math.
/// - Implement this interface directly when you need custom compound formats (like `"1m 30s"`), calendar-aware
///   labels (like `"yesterday"`), or custom domain types, while letting Aphrodite manage the reactive signal and
///   timers.
@FunctionalInterface
public interface RelativeTimeResolver<T> {

    /// Resolves the value for `target` at `now`, along with how long to wait until the next change.
    @NotNull Scheduled<T> resolve(@NotNull Instant now, @NotNull Instant target);

    /// Returns a resolver that transforms each produced value with `mapper`, keeping the same update schedule.
    default <R> @NotNull RelativeTimeResolver<R> map(@NotNull Function<? super T, ? extends R> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return (now, target) -> resolve(now, target).map(mapper);
    }
}
