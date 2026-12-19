package dev.blitical.aphrodite.reactive;

import dev.blitical.aphrodite.reactive.time.Timer;
import org.jetbrains.annotations.NotNull;

/// The thread that **owns** a group of signals, effects and scopes.
///
/// - Everything created in a domain **only runs on that domain's thread**, so it never needs locks.
/// - **Paper:** every domain is the main thread.
/// - **Folia:** a domain is either the global region thread or the region that owns an entity.
/// - Get one from [Reactive#globalDomain()] or [Reactive#domain(org.bukkit.entity.Entity)].
public interface Domain {

    boolean isOwnerThread();

    /// Runs `task` soon on the owning thread.
    ///
    /// **Retired domains drop tasks.** An entity's domain retires when the entity is removed.
    void execute(@NotNull Runnable task);

    /// Like [#execute(Runnable)], but **runs `dropped` instead** if the domain drops `task`.
    ///
    /// - `dropped` may run on **any thread**, right away or once the domain retires.
    /// - Exactly one of the two runs, unless the server shuts down first.
    void execute(@NotNull Runnable task, @NotNull Runnable dropped);

    /// Runs `task` on the owning thread **after `delayTicks` ticks**.
    ///
    /// - Close the returned [Timer] to cancel it.
    /// - Retired domains drop the task.
    /// - Usually you want [Scope#timeout(long, Runnable)] instead, which cancels by itself when its scope closes.
    ///
    /// @throws IllegalArgumentException if `delayTicks` is less than 1
    @NotNull Timer executeLater(long delayTicks, @NotNull Runnable task);

    /// Reports `error` **the same way a failing effect's error is reported**, without stopping anything.
    ///
    /// Use it for problems that shouldn't break the whole GUI, like a duplicate key in a list.
    void report(@NotNull Throwable error);
}
