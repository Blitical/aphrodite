package dev.blitical.aphrodite.event.bridge;

import org.jetbrains.annotations.NotNull;

/// Subscribes to a platform that has **one listener for every event**.
@FunctionalInterface
public interface CatchAllBinding<B> {

    /// Subscribes to the platform. Aphrodite closes the result once no screen listens to any of its events anymore.
    @NotNull AutoCloseable bind(@NotNull EventSink<B> sink) throws Exception;
}
