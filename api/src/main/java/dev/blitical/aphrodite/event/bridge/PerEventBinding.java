package dev.blitical.aphrodite.event.bridge;

import dev.blitical.aphrodite.event.ListenOptions;
import org.jetbrains.annotations.NotNull;

/// Subscribes to **one event class** of a per-event platform.
public interface PerEventBinding<B> {

    /// Listeners of one event class with **equal groups share a subscription**. The default groups by the full
    /// [ListenOptions], so each priority gets its own.
    default @NotNull Object group(@NotNull Class<? extends B> eventClass, @NotNull ListenOptions options) {
        return options;
    }

    /// Subscribes to the platform. Aphrodite closes the result once no screen listens anymore.
    @NotNull AutoCloseable bind(@NotNull EventSubscription<? extends B> subscription) throws Exception;
}
