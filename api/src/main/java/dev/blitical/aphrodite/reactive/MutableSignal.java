package dev.blitical.aphrodite.reactive;

import java.util.function.UnaryOperator;
import org.jetbrains.annotations.NotNull;

/// A [Signal] you can change.
///
/// - **Any thread can write.** Writes from other threads are queued onto the signal's [Domain], so
///   `CompletableFuture` callbacks can set signals directly.
/// - Writing a value equal to the current one does nothing, so readers never re-run for no reason.
/// - On the owning thread, `get` returns the new value right away. Effects that read it re-run together a moment
///   later, not inside `set`.
public interface MutableSignal<T> extends Signal<T> {

    void set(@NotNull T value);

    /// Changes the value based on the current one.
    ///
    /// `updater` always runs on the owning thread, so **two threads updating at once never lose a change**.
    ///
    /// ```java
    /// clicks.update(count -> count + 1);
    /// ```
    void update(@NotNull UnaryOperator<T> updater);

    /// A view of this signal that **can't be written**.
    ///
    /// Hand this out when other code should read your state but not change it.
    @NotNull Signal<T> readOnly();
}
