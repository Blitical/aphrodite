package dev.blitical.aphrodite.core.event.bridge;

import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.bridge.BridgeBinder;
import dev.blitical.aphrodite.event.bridge.EventBridge;
import dev.blitical.aphrodite.event.bridge.EventSubscription;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/// Bridges **every Bukkit event**, one listener per event class and listen options.
///
/// Bukkit hands a listener the subclasses that share its event's handler list too, so only instances of the
/// subscribed class are passed on.
final class BukkitBridge implements EventBridge {

    static final @NotNull BukkitBridge INSTANCE = new BukkitBridge();

    private BukkitBridge() {
    }

    @Override
    public void bind(@NotNull BridgeBinder binder) {
        Plugin plugin = binder.plugin();
        binder.perEvent(Event.class, subscription -> subscribe(plugin, subscription));
    }

    private static <E extends Event> @NotNull AutoCloseable subscribe(@NotNull Plugin plugin,
            @NotNull EventSubscription<E> subscription) {
        Class<E> eventClass = subscription.eventClass();
        ListenOptions options = subscription.options();
        Listener listener = new Listener() {
        };
        plugin.getServer().getPluginManager().registerEvent(eventClass, listener, options.priority(),
                (ignored, event) -> {
                    if (eventClass.isInstance(event)) {
                        subscription.accept(eventClass.cast(event));
                    }
                }, plugin, options.ignoreCancelled());
        return () -> HandlerList.unregisterAll(listener);
    }
}
