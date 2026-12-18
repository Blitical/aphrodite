package dev.blitical.aphrodite.reactive.time;

import org.jetbrains.annotations.NotNull;

/// When a [Flash] is on and off. Create one with [Flash#monostable(long)] or [Flash#astable(long, long)].
///
/// - **On phase:** the flash holds its value for `onTicks`.
/// - **Off phase:** it is empty for `offTicks`, then turns on again.
/// - It stops after `times` on phases, or **never stops by itself** when `times` is [#FOREVER].
///
/// @param onTicks how long each on phase lasts
/// @param offTicks how long each off phase lasts
/// @param times how many on phases to run, or [#FOREVER]
/// @param retrigger whether [Flash#show(Object)] **restarts** a running flash, instead of being ignored
/// @param startsOff whether a flash starts with an off phase instead of an on phase
public record FlashPattern(long onTicks, long offTicks, int times, boolean retrigger, boolean startsOff) {

    public static final int FOREVER = 0;

    /// @throws IllegalArgumentException if `onTicks` is less than 1, `offTicks` or `times` is negative, or a flash that
    ///         runs forever has no off phase
    public FlashPattern {
        if (onTicks < 1) {
            throw new IllegalArgumentException("onTicks must be at least 1, got " + onTicks);
        }
        if (offTicks < 0 || times < 0) {
            throw new IllegalArgumentException("offTicks and times can't be negative, got " + offTicks + " and "
                    + times);
        }
        if (times == FOREVER && offTicks < 1) {
            throw new IllegalArgumentException("A flash that runs forever needs an off phase of at least 1 tick");
        }
    }

    /// This pattern, stopping after `count` on phases.
    ///
    /// @throws IllegalArgumentException if `count` is less than 1
    public @NotNull FlashPattern times(int count) {
        if (count < 1) {
            throw new IllegalArgumentException("count must be at least 1, got " + count);
        }
        return new FlashPattern(onTicks, offTicks, count, retrigger, startsOff);
    }

    /// This pattern, where [Flash#show(Object)] restarts a running flash (`true`, the default) or is ignored while
    /// it runs (`false`).
    public @NotNull FlashPattern retrigger(boolean restart) {
        return new FlashPattern(onTicks, offTicks, times, restart, startsOff);
    }

    /// This pattern, **starting with an off phase**, so the value first appears after `offTicks`.
    public @NotNull FlashPattern startOff() {
        return new FlashPattern(onTicks, offTicks, times, retrigger, true);
    }
}
