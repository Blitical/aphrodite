package dev.blitical.aphrodite.event.bridge;

import dev.blitical.aphrodite.event.ListenOptions;
import org.jetbrains.annotations.NotNull;

/// One event class and group of a [PerEventBinding].
public interface EventSubscription<E> {

    @NotNull Class<E> eventClass();

    /// The options of the first listener in the group.
    @NotNull ListenOptions options();

    /// Delivers `event` to every screen listening in this group. **Any thread.** Failures are logged, not thrown.
    void accept(@NotNull E event);
}
