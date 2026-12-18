package dev.blitical.aphrodite.core.event.bridge;

import dev.blitical.aphrodite.event.ListenOptions;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/// The events one bridge declared, and the channels open for them. **Under the hub's lock.**
sealed interface Declaration permits PerEventDeclaration, CatchAllDeclaration {

    /// Every event class this declaration covers extends this.
    @NotNull Class<?> baseType();

    /// The channel listeners of `type` with `options` share, opened if needed.
    @NotNull Channel channel(@NotNull EventHub hub, @NotNull Class<?> type, @NotNull ListenOptions options);

    /// Closes every open channel. Under the hub's lock.
    ///
    /// @return what unsubscribes the platform, to run once the lock is released
    @NotNull List<Runnable> closeAll();
}
