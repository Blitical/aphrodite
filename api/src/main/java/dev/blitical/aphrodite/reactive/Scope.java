package dev.blitical.aphrodite.reactive;

import dev.blitical.aphrodite.reactive.time.Flash;
import dev.blitical.aphrodite.reactive.time.FlashPattern;
import dev.blitical.aphrodite.reactive.time.RelativeTimeFormat;
import dev.blitical.aphrodite.reactive.time.RelativeTimeResolver;
import dev.blitical.aphrodite.reactive.time.Scheduled;
import dev.blitical.aphrodite.reactive.time.Timer;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Owns signals, effects and cleanups, and **throws them all away together** when it closes.
///
/// Closing a scope is how a GUI cleans up after itself: every effect stops, every subscription is removed and every
/// cleanup runs.
///
/// - Everything you create here belongs to this scope's [Domain].
/// - **Created inside a running effect?** Then it belongs to that effect's current run instead, and is thrown away
///   before the effect runs again.
/// - **Catching exceptions inside a computed or effect?** Rethrow anything you don't handle yourself. Aphrodite uses
///   an internal exception to pause code that is waiting for a value from another domain.
public interface Scope extends AutoCloseable {

    /// Context key for the [Clock] used by time-based signals such as [#scheduled(Supplier)] and
    /// [#relativeTime(Instant)] when no explicit clock is passed.
    ///
    /// Provide a custom clock on this scope or a parent scope with `#provide(CLOCK, myClock)` **before** creating
    /// time-based signals (for example in tests). When not provided, [Clock#systemUTC()] is used.
    @NotNull ContextKey<Clock> CLOCK = ContextKey.of("aphrodite:clock", Clock.class);

    /// A new [MutableSignal] that starts at `initial`.
    ///
    /// Setting a value that `equals` the current one does nothing.
    <T> @NotNull MutableSignal<T> signal(@NotNull T initial);

    /// Like [#signal(Object)], but **you decide what counts as equal**.
    ///
    /// Handy when `equals` is too strict, for example to ignore tiny changes in a number.
    <T> @NotNull MutableSignal<T> signal(@NotNull T initial, @NotNull BiPredicate<? super T, ? super T> equality);

    /// A value **calculated from other signals**, and cached.
    ///
    /// - It only recalculates when it is read **and** something it read has changed.
    /// - If the new result equals the old one, its readers don't re-run.
    ///
    /// ```java
    /// Signal<String> label = scope.computed(() -> "Clicks: " + clicks.get());
    /// ```
    <T> @NotNull Signal<T> computed(@NotNull Supplier<? extends T> computation);

    /// Like [#computed(Supplier)], but **you decide what counts as equal**.
    <T> @NotNull Signal<T> computed(@NotNull Supplier<? extends T> computation,
            @NotNull BiPredicate<? super T, ? super T> equality);

    /// Runs `body` now, then **again every time a signal it read changes**.
    ///
    /// - Runs right away on the owning thread. From any other thread it runs soon.
    /// - Many changes in a row cause **one** re-run, not one per change.
    /// - Call [#onCleanup(Runnable)] inside `body` to undo what the previous run did.
    ///
    /// ```java
    /// scope.effect(() -> inventory.setItem(13, icon.get()));
    /// ```
    @NotNull Effect effect(@NotNull Runnable body);

    /// Registers code to run when something ends.
    ///
    /// - **Inside an effect:** runs before that effect's next run, and when the effect stops.
    /// - **Anywhere else:** runs when this scope closes.
    /// - Cleanups run **newest first**.
    void onCleanup(@NotNull Runnable cleanup);

    /// A new scope inside this one.
    ///
    /// **It closes when this scope closes**, or earlier if you close it yourself.
    @NotNull Scope child();

    /// Shares `value` under `key` with this scope and every scope inside it.
    ///
    /// - Read it back with [#use(ContextKey)] or [#find(ContextKey)].
    /// - **Owning thread only**, just like `use` and `find`. Other threads get an [IllegalStateException].
    <T> void provide(@NotNull ContextKey<T> key, @NotNull T value);

    /// The value for `key`, from this scope or the closest parent that provides it.
    ///
    /// @throws java.util.NoSuchElementException if nothing up the chain provides `key`
    <T> @NotNull T use(@NotNull ContextKey<T> key);

    /// Like [#use(ContextKey)], but returns `null` instead of throwing when nothing provides `key`.
    <T> @Nullable T find(@NotNull ContextKey<T> key);

    /// Loads a value **in the background** and tracks its progress as a [Resource].
    ///
    /// - Starts as [Resource.Loading], then becomes [Resource.Ready] or [Resource.Failed].
    /// - `loader` is tracked: when a signal it read changes, it loads again and **the older load is ignored**.
    /// - Results that arrive after this scope closed are dropped.
    ///
    /// ```java
    /// Signal<Resource<Profile>> profile = scope.resource(() -> database.loadProfile(playerId));
    /// ```
    <T> @NotNull Signal<Resource<T>> resource(@NotNull Supplier<CompletableFuture<T>> loader);

    /// Runs `task` once, on the owning thread, **after `ticks` ticks**.
    ///
    /// - **Cancelled by itself** when this scope closes.
    /// - Created inside an effect? Then it is cancelled before that effect runs again.
    ///
    /// ```java
    /// scope.timeout(40, () -> status.set("Ready"));
    /// ```
    ///
    /// @throws IllegalArgumentException if `ticks` is less than 1
    @NotNull Timer timeout(long ticks, @NotNull Runnable task);

    /// Runs `task` on the owning thread **every `ticks` ticks**, starting `ticks` ticks from now.
    ///
    /// Stops when you close it or when this scope closes, just like [#timeout(long, Runnable)].
    ///
    /// @throws IllegalArgumentException if `ticks` is less than 1
    @NotNull Timer interval(long ticks, @NotNull Runnable task);

    /// Like [#interval(long, Runnable)], but the task **gets its own [Timer]**, so it can stop itself.
    ///
    /// ```java
    /// scope.interval(20, timer -> {
    ///     if (secondsLeft.get() == 0) {
    ///         timer.close();
    ///         return;
    ///     }
    ///     secondsLeft.update(seconds -> seconds - 1);
    /// });
    /// ```
    ///
    /// @throws IllegalArgumentException if `ticks` is less than 1
    @NotNull Timer interval(long ticks, @NotNull Consumer<? super Timer> task);

    /// A new [Flash] that **clears itself `ticks` ticks** after each [Flash#show(Object)].
    ///
    /// Same as `flash(Flash.monostable(ticks))`. Its countdown stops when this scope closes.
    ///
    /// @throws IllegalArgumentException if `ticks` is less than 1
    <T> @NotNull Flash<T> flash(long ticks);

    /// A new [Flash] that turns on and off following `pattern`, like [Flash#astable(long, long)] for blinking.
    ///
    /// Its timers stop when this scope closes.
    <T> @NotNull Flash<T> flash(@NotNull FlashPattern pattern);

    /// A signal that **re-evaluates itself on a schedule** decided by each run's [Scheduled] result.
    ///
    /// - Any signals read inside `evaluator` are tracked: when one changes, the signal immediately re-evaluates and
    ///   reschedules its next wake-up.
    /// - Returning [Scheduled#terminal(Object)] stops scheduling further timers until a tracked dependency changes.
    /// - Uses `Objects::equals` to suppress downstream updates when the value hasn't changed, and the scope's [#CLOCK]
    ///   context (defaulting to [Clock#systemUTC()]) to keep deadlines accurate under TPS lag.
    default <T> @NotNull Signal<T> scheduled(@NotNull Supplier<? extends Scheduled<? extends T>> evaluator) {
        return scheduled(evaluator, Objects::equals);
    }

    /// Like [#scheduled(Supplier)], but **you decide what counts as equal**.
    <T> @NotNull Signal<T> scheduled(@NotNull Supplier<? extends Scheduled<? extends T>> evaluator,
            @NotNull BiPredicate<? super T, ? super T> equality);

    /// Like [#scheduled(Supplier, BiPredicate)], using an explicit `clock` for deadline tracking instead of the
    /// scope's [#CLOCK] context.
    <T> @NotNull Signal<T> scheduled(@NotNull Supplier<? extends Scheduled<? extends T>> evaluator,
            @NotNull BiPredicate<? super T, ? super T> equality, @NotNull Clock clock);

    /// A signal that **polls `sampler` every `ticks` ticks** and updates only when its string representation changes.
    ///
    /// - Samples immediately on the owning thread, then every `ticks` ticks until this scope closes.
    /// - Snapshots `toString()` on each sample and compares against the previous snapshot with `Objects::equals`, so
    ///   distinct objects that render identically do not trigger redundant UI updates, while in-place mutations that
    ///   change `toString()` are still detected. Use [#poll(long, Supplier, BiPredicate)] for custom equality.
    /// - `sampler` runs untracked so reading a signal inside it does not cause off-cadence sampling.
    ///
    /// @throws IllegalArgumentException if `ticks` is less than 1
    <T> @NotNull Signal<T> poll(long ticks, @NotNull Supplier<? extends T> sampler);

    /// Like [#poll(long, Supplier)], but **you decide what counts as equal**.
    ///
    /// @throws IllegalArgumentException if `ticks` is less than 1
    <T> @NotNull Signal<T> poll(long ticks, @NotNull Supplier<? extends T> sampler,
            @NotNull BiPredicate<? super T, ? super T> equality);

    /// A signal showing how far `target` is from now (e.g. `"1 second ago"` or `"in 5 seconds"`), updating adaptively
    /// as the display boundary changes.
    ///
    /// Uses [RelativeTimeFormat#longEnglish()] and the scope's [#CLOCK] context (defaulting to [Clock#systemUTC()]).
    /// Provide [#CLOCK] on this scope or a parent before calling this method.
    default @NotNull Signal<String> relativeTime(@NotNull Instant target) {
        return relativeTime(Signal.constant(Objects.requireNonNull(target, "target")),
                RelativeTimeFormat.longEnglish());
    }

    /// Like [#relativeTime(Instant)], for a **reactive** target timestamp. Changing `target` immediately updates the
    /// formatted text and reschedules the next wake-up.
    default @NotNull Signal<String> relativeTime(@NotNull Signal<Instant> target) {
        return relativeTime(target, RelativeTimeFormat.longEnglish());
    }

    /// Like [#relativeTime(Instant)], customized with `resolver` (such as a [RelativeTimeFormat] or custom
    /// [RelativeTimeResolver]).
    default <T> @NotNull Signal<T> relativeTime(@NotNull Instant target,
            @NotNull RelativeTimeResolver<T> resolver) {
        return relativeTime(Signal.constant(Objects.requireNonNull(target, "target")), resolver);
    }

    /// Like [#relativeTime(Instant, RelativeTimeResolver)], using an explicit `clock` instead of the scope's [#CLOCK]
    /// context.
    default <T> @NotNull Signal<T> relativeTime(@NotNull Instant target,
            @NotNull RelativeTimeResolver<T> resolver, @NotNull Clock clock) {
        return relativeTime(Signal.constant(Objects.requireNonNull(target, "target")), resolver, clock);
    }

    /// A reactive relative-time signal driven by `target` and `resolver`, using the scope's [#CLOCK] context
    /// (defaulting to [Clock#systemUTC()]).
    default <T> @NotNull Signal<T> relativeTime(@NotNull Signal<Instant> target,
            @NotNull RelativeTimeResolver<T> resolver) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(resolver, "resolver");
        return scheduled(() -> {
            Clock found = find(CLOCK);
            Clock activeClock = found != null ? found : Clock.systemUTC();
            return resolver.resolve(activeClock.instant(), target.get());
        });
    }

    /// Like [#relativeTime(Signal, RelativeTimeResolver)], using an explicit `clock` instead of the scope's [#CLOCK]
    /// context.
    default <T> @NotNull Signal<T> relativeTime(@NotNull Signal<Instant> target,
            @NotNull RelativeTimeResolver<T> resolver, @NotNull Clock clock) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(resolver, "resolver");
        Objects.requireNonNull(clock, "clock");
        return scheduled(() -> resolver.resolve(clock.instant(), target.get()), Objects::equals, clock);
    }

    /// Runs `action` right away **without subscribing** the running computed or effect to what it reads.
    ///
    /// - Anything created inside belongs to **this scope**, not to the running effect's current run, so it survives
    ///   the effect running again.
    /// - Use it in effects that keep their own state across runs, like a pane that adds and removes rows by key.
    ///
    /// @throws IllegalStateException if called from another thread
    void untracked(@NotNull Runnable action);

    @NotNull Domain domain();

    /// Closes this scope: **stops every effect, closes every child and runs every cleanup**, newest first.
    ///
    /// - Closing twice is fine.
    /// - From another thread, the close is queued onto the owning thread.
    /// - If the domain retires first (for example, the player logs out), the scope closes by itself.
    @Override
    void close();

    /// Whether closing has **fully finished**.
    ///
    /// A close queued from another thread reports `false` until it has actually run.
    boolean isClosed();
}
