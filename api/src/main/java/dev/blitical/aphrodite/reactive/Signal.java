package dev.blitical.aphrodite.reactive;

import org.jetbrains.annotations.NotNull;

/// A value that **tells its readers when it changes**, so nothing has to keep checking it.
///
/// - **Never null.** Use `Optional` or your own "empty" value instead.
/// - Belongs to one [Domain], the thread that owns it.
/// - Create one with [Scope#signal(Object)].
public interface Signal<T> {

    /// Reads the value **and subscribes** whatever is running right now.
    ///
    /// - **Inside a computed or effect:** that code re-runs when this value changes.
    /// - **Anywhere else:** works exactly like [#peek()].
    @NotNull T get();

    /// Reads the value **without subscribing**.
    ///
    /// Use it when you need the value once and don't want to re-run when it changes.
    @NotNull T peek();

    /// A signal whose value **never changes**.
    ///
    /// Reading it subscribes nothing, so it costs no more than reading a field.
    static <T> @NotNull Signal<T> constant(@NotNull T value) {
        return new ConstantSignal<>(value);
    }
}
