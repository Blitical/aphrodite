package dev.blitical.aphrodite.reactive;

import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;

/// The reactive engine: **where domains and root scopes come from**.
///
/// Get it with `AphroditeProvider.get().reactive()`.
public interface Reactive {

    /// The domain owned by the global region thread.
    ///
    /// - **Paper:** this is the main thread.
    /// - Use it for state many players share, like a server-wide counter.
    @NotNull Domain globalDomain();

    /// The domain owned by whichever region currently owns `entity`.
    ///
    /// - Use it for one player's GUI state.
    /// - **It retires when the entity is removed**, for example when the player logs out. Its scopes then close by
    ///   themselves.
    /// - Cleanups of a retired domain run on the global region thread, so **don't touch the world near the entity in
    ///   them**.
    ///
    /// @throws IllegalStateException if Aphrodite is shutting down
    @NotNull Domain domain(@NotNull Entity entity);

    /// A scope in the global domain that **lives as long as Aphrodite**, for state every viewer shares.
    ///
    /// - Signals created here can be read from any screen, and update every viewer at once.
    /// - It closes when Aphrodite shuts down. Don't close it yourself.
    ///
    /// ```java
    /// MutableSignal<List<Listing>> listings = reactive.shared().signal(List.of());
    /// ```
    @NotNull Scope shared();

    /// A new top-level [Scope] in `domain`.
    ///
    /// **You own it:** close it when you're done, or it lives until its domain retires.
    ///
    /// @throws IllegalStateException if Aphrodite is shutting down
    @NotNull Scope rootScope(@NotNull Domain domain);

    /// Runs the waiting effects of `domain` **right now**, instead of at the next scheduled flush.
    ///
    /// - **Owning thread only.**
    /// - You rarely need this: effects already run a moment after a change.
    void flush(@NotNull Domain domain);
}
