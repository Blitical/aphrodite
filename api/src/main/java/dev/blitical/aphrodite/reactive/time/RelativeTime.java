package dev.blitical.aphrodite.reactive.time;

import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// A structured snapshot of a relative timestamp, such as **5 seconds in the future** or **2 minutes in the past**.
///
/// Use [RelativeTimeFormat#structured()] when you want to render rich outputs (for example Adventure `Component`s with
/// dynamic colors) while letting Aphrodite handle the bucketing and adaptive scheduling.
///
/// @param amount non-negative quantity in [#unit()] (always `0` when [#direction()] is [Direction#NOW])
/// @param unit the unit of [#amount()]
/// @param direction whether the target is in the past, now, or in the future
public record RelativeTime(long amount, @NotNull RelativeUnit unit, @NotNull Direction direction) {

    public RelativeTime {
        if (amount < 0) {
            throw new IllegalArgumentException("amount can't be negative, got " + amount);
        }
        Objects.requireNonNull(unit, "unit");
        Objects.requireNonNull(direction, "direction");
        if (direction == Direction.NOW && amount != 0) {
            throw new IllegalArgumentException("amount must be 0 when direction is NOW, got " + amount);
        }
    }

    public boolean isPast() {
        return direction == Direction.PAST;
    }

    public boolean isNow() {
        return direction == Direction.NOW;
    }

    public boolean isFuture() {
        return direction == Direction.FUTURE;
    }

    /// Where the target timestamp lies relative to now.
    public enum Direction {
        PAST,
        NOW,
        FUTURE
    }
}
