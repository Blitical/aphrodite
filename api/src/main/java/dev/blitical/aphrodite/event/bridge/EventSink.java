package dev.blitical.aphrodite.event.bridge;

import org.jetbrains.annotations.NotNull;

/// Receives every event of a [CatchAllBinding]'s platform.
public interface EventSink<B> {

    /// Whether any screen listens to events of `eventClass`. Use it to skip work, like decoding a packet, early.
    boolean listensTo(@NotNull Class<?> eventClass);

    /// Delivers `event` to every screen listening to its class. **Any thread.** Events nobody listens to are ignored
    /// cheaply, and failures are logged, not thrown.
    void accept(@NotNull B event);
}
