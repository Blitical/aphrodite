package dev.blitical.aphrodite.reactive;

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
}
