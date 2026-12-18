package dev.blitical.aphrodite.reactive.time;

import dev.blitical.aphrodite.reactive.Signal;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/// A signal that shows a value **for a while, then clears itself**, once or over and over.
///
/// - Create one with [dev.blitical.aphrodite.reactive.Scope#flash(FlashPattern)].
/// - **Monostable** means "turns on once, then turns itself off". Good for error messages.
/// - **Astable** means "keeps blinking on and off until you stop it". Good for warnings.
/// - Empty until you call [#show(Object)].
/// - Any thread can call `show` and `stop`. Like signal writes, calls from other threads are queued.
///
/// ```java
/// Flash<String> error = context.flash(Flash.monostable(60));     // on for 3 seconds
/// Flash<String> warning = context.flash(Flash.astable(10, 10));  // blinks every half second
///
/// error.show("Not enough coins");
/// warning.show("Low balance");
/// warning.stop();
/// ```
public interface Flash<T> extends Signal<Optional<T>> {

    /// On for `onTicks`, then off. **Showing again restarts it.**
    ///
    /// @throws IllegalArgumentException if `onTicks` is less than 1
    static @NotNull FlashPattern monostable(long onTicks) {
        return new FlashPattern(onTicks, 0, 1, true, false);
    }

    /// On for `onTicks`, off for `offTicks`, and again, **until [#stop()]** or until [FlashPattern#times(int)] on
    /// phases ran.
    ///
    /// @throws IllegalArgumentException if either is less than 1
    static @NotNull FlashPattern astable(long onTicks, long offTicks) {
        if (offTicks < 1) {
            throw new IllegalArgumentException("offTicks must be at least 1, got " + offTicks);
        }
        return new FlashPattern(onTicks, offTicks, FlashPattern.FOREVER, true, false);
    }

    /// Starts the flash with `value`.
    ///
    /// While it runs, this **restarts it** with the new value, unless its pattern turned
    /// [FlashPattern#retrigger(boolean)] off.
    void show(@NotNull T value);

    /// Stops the flash and **clears it right away**.
    void stop();

    /// Whether the flash is running, in an on or off phase. Exact on the owning thread only.
    boolean isRunning();

    /// **Ticks left in the current phase**, on or off, or `0` while stopped. Use it to show a countdown.
    ///
    /// - It updates every tick, so turn it into the unit you show with a computed. The computed only changes once a
    ///   second, so the screen doesn't redraw every tick.
    /// - It only starts counting once you ask for it, so **ask for it before you call [#show(Object)]**, normally
    ///   while building the screen.
    ///
    /// ```java
    /// Flash<Boolean> cooldown = ui.flash(60);
    /// Signal<Long> seconds = ui.computed(() -> (cooldown.remaining().get() + 19) / 20);
    /// ```
    @NotNull Signal<Long> remaining();

    /// Runs `action` each time the flash **finishes on its own**, after its last on phase.
    ///
    /// - It doesn't run on [#stop()], or when [#show(Object)] restarts the flash.
    /// - An astable flash without [FlashPattern#times(int)] never finishes.
    /// - Use it to start the next step of a flow:
    ///
    /// ```java
    /// waiting.onFinish(() -> confirmWindow.show(true));
    /// ```
    void onFinish(@NotNull Runnable action);
}
