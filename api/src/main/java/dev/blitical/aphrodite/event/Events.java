package dev.blitical.aphrodite.event;

import dev.blitical.aphrodite.event.bridge.EventBridge;
import dev.blitical.aphrodite.event.bridge.EventResolver;
import dev.blitical.aphrodite.event.bridge.Registration;
import org.jetbrains.annotations.NotNull;

/// Where events **enter** Aphrodite screens: published by you, or arriving through a bridge.
///
/// Get it with `AphroditeProvider.get().events()`.
///
/// - A [resolver](EventResolver) works out whose screen each event is for, and which cell, if any.
/// - A [bridge](EventBridge) connects a platform, like PacketEvents, so screens can listen to its events directly.
///   Bukkit events are bridged already.
/// - Elements then just listen with `context.on(type, handler)`, for any event class.
public interface Events {

    /// Delivers `event` to the screens its resolver names.
    ///
    /// - **Any thread.** Delivery always happens on each viewer's own thread.
    /// - [ViewerEvent]s and [TargetedEvent]s need no resolver.
    /// - Events no resolver handles, or for viewers without an Aphrodite screen, are ignored.
    void publish(@NotNull Object event);

    /// Uses `resolver` for events of `type` and its subclasses, **instead of** a less specific one. **Any thread.**
    ///
    /// Registering one for the same `type` again replaces it until the newer registration is closed.
    <E> @NotNull Registration resolve(@NotNull Class<E> type, @NotNull EventResolver<? super E> resolver);

    /// Connects a platform's events to screens. **Any thread.**
    ///
    /// - **Register bridges before screens listen to their events**, like in `onEnable`. A screen already listening
    ///   keeps the bridge it got.
    /// - Closing the registration unsubscribes the bridge from its platform.
    ///
    /// @throws IllegalArgumentException if the bridge fails to declare its events
    @NotNull Registration bridge(@NotNull EventBridge bridge);
}
