package dev.blitical.aphrodite.core.event.bridge;

import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.bridge.PerEventBinding;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// A per-event platform: **one channel per event class and group**.
final class PerEventDeclaration<B> implements Declaration {

    private final @NotNull Class<B> baseType;
    private final @NotNull PerEventBinding<B> binding;
    private final @NotNull Map<Key, Channel> channels = new HashMap<>();

    PerEventDeclaration(@NotNull Class<B> baseType, @NotNull PerEventBinding<B> binding) {
        this.baseType = Objects.requireNonNull(baseType, "baseType");
        this.binding = Objects.requireNonNull(binding, "binding");
    }

    @Override
    public @NotNull Class<B> baseType() {
        return baseType;
    }

    @Override
    public @NotNull Channel channel(@NotNull EventHub hub, @NotNull Class<?> type, @NotNull ListenOptions options) {
        Class<? extends B> eventClass = type.asSubclass(baseType);
        Key key = new Key(eventClass, Objects.requireNonNull(binding.group(eventClass, options),
                "The bridge returned no group"));
        Channel open = channels.get(key);
        if (open != null) {
            return open;
        }

        Channel created = new PerEventChannel<>(hub, closed -> channels.remove(key, closed), binding, eventClass,
                options);
        channels.put(key, created);
        return created;
    }

    @Override
    public @NotNull List<Runnable> closeAll() {
        List<Runnable> unsubscribes = new ArrayList<>(channels.size());
        for (Channel channel : channels.values()) {
            unsubscribes.add(channel.detach());
        }
        channels.clear();
        return unsubscribes;
    }

    private record Key(@NotNull Class<?> eventClass, @NotNull Object group) {
    }
}
