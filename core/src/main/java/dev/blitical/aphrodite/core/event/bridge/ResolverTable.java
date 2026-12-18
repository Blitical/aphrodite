package dev.blitical.aphrodite.core.event.bridge;

import dev.blitical.aphrodite.event.TargetedEvent;
import dev.blitical.aphrodite.event.ViewerEvent;
import dev.blitical.aphrodite.event.bridge.EventResolver;
import dev.blitical.aphrodite.event.bridge.Registration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryEvent;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Finds the resolver for each event class: **the most specific registered one**, the newest on a tie, and the
/// built-in ones only when no registered one matches. **Any thread.**
final class ResolverTable {

    private static final @NotNull List<Entry<?>> DEFAULTS = List.of(
            new Entry<>(TargetedEvent.class, (event, sink) -> sink.target(viewerOf(event), event.target())),
            new Entry<>(ViewerEvent.class, (event, sink) -> sink.screen(viewerOf(event))),
            new Entry<>(InventoryClickEvent.class,
                    EventResolver.slot(InventoryClickEvent::getWhoClicked, InventoryClickEvent::getRawSlot)),
            new Entry<>(InventoryEvent.class, EventResolver.screen(event -> event.getView().getPlayer())),
            new Entry<>(PlayerEvent.class, EventResolver.screen(PlayerEvent::getPlayer)),
            new Entry<>(EntityEvent.class, EventResolver.screen(EntityEvent::getEntity)));
    private static final @NotNull Entry<Object> UNRESOLVED = new Entry<>(Object.class, (event, sink) -> {
    });

    private final @NotNull List<Entry<?>> registered = new CopyOnWriteArrayList<>();
    private final @NotNull Map<Class<?>, Entry<?>> cache = new ConcurrentHashMap<>();

    <E> @NotNull Registration add(@NotNull Class<E> type, @NotNull EventResolver<? super E> resolver) {
        Entry<E> entry = new Entry<>(Objects.requireNonNull(type, "type"),
                Objects.requireNonNull(resolver, "resolver"));
        registered.add(entry);
        cache.clear();
        return () -> {
            if (registered.removeIf(listed -> listed == entry)) {
                cache.clear();
            }
        };
    }

    /// Sends `event` wherever its resolver says. Events nothing resolves go nowhere.
    void resolve(@NotNull Object event, @NotNull EventResolver.Sink sink) {
        cache.computeIfAbsent(event.getClass(), this::find).accept(event, sink);
    }

    private @NotNull Entry<?> find(@NotNull Class<?> eventClass) {
        Entry<?> found = mostSpecific(registered, eventClass);
        if (found == null) {
            found = mostSpecific(DEFAULTS, eventClass);
        }
        return found == null ? UNRESOLVED : found;
    }

    private static @Nullable Entry<?> mostSpecific(@NotNull List<Entry<?>> entries, @NotNull Class<?> eventClass) {
        Entry<?> best = null;
        for (Entry<?> entry : entries) {
            if (entry.type.isAssignableFrom(eventClass) && (best == null || best.type.isAssignableFrom(entry.type))) {
                best = entry;
            }
        }
        return best;
    }

    private static @NotNull Player viewerOf(@NotNull ViewerEvent event) {
        return Objects.requireNonNull(event.viewer(), "The event's viewer was null");
    }

    private record Entry<E>(@NotNull Class<E> type, @NotNull EventResolver<? super E> resolver) {

        void accept(@NotNull Object event, @NotNull EventResolver.Sink sink) {
            resolver.resolve(type.cast(event), sink);
        }
    }
}
