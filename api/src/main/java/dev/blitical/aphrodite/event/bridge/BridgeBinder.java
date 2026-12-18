package dev.blitical.aphrodite.event.bridge;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/// What an [EventBridge] declares its events with.
public interface BridgeBinder {

    /// For platforms that **subscribe per event class**, like Bukkit. Each class screens listen to gets its own
    /// subscription.
    <B> void perEvent(@NotNull Class<B> baseType, @NotNull PerEventBinding<B> binding);

    /// For platforms with **one listener for every event**. Aphrodite routes each event by its class, and skips
    /// classes nobody listens to cheaply.
    <B> void catchAll(@NotNull Class<B> baseType, @NotNull CatchAllBinding<B> binding);

    /// The plugin Aphrodite runs inside, to subscribe with.
    @NotNull Plugin plugin();
}
