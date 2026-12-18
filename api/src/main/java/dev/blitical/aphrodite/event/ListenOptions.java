package dev.blitical.aphrodite.event;

import java.util.Objects;
import org.bukkit.event.EventPriority;
import org.jetbrains.annotations.NotNull;

/// How a subscription wants **bridged events** delivered, like Bukkit's `@EventHandler` settings.
///
/// - Bridges decide what the options mean. The Bukkit bridge listens at `priority`, and skips events another plugin
///   already cancelled when `ignoreCancelled` is set.
/// - Events Aphrodite delivers itself, like clicks, or that you [Events#publish(Object)], ignore the options.
///
/// ```java
/// context.on(PlayerItemHeldEvent.class, ListenOptions.at(EventPriority.HIGH).ignoringCancelled(), held -> ...);
/// ```
///
/// @param priority when the bridge delivers the event, compared to other plugins' listeners
/// @param ignoreCancelled whether events another plugin already cancelled are skipped
public record ListenOptions(@NotNull EventPriority priority, boolean ignoreCancelled) {

    /// [EventPriority#NORMAL], cancelled events included.
    public static final @NotNull ListenOptions DEFAULT = new ListenOptions(EventPriority.NORMAL, false);

    public ListenOptions {
        Objects.requireNonNull(priority, "priority");
    }

    public static @NotNull ListenOptions at(@NotNull EventPriority priority) {
        return new ListenOptions(priority, false);
    }

    /// These options, skipping events another plugin already cancelled.
    public @NotNull ListenOptions ignoringCancelled() {
        return new ListenOptions(priority, true);
    }
}
