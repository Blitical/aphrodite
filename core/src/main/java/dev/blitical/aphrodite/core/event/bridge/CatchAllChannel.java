package dev.blitical.aphrodite.core.event.bridge;

import dev.blitical.aphrodite.event.bridge.CatchAllBinding;
import dev.blitical.aphrodite.event.bridge.EventSink;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/// A catch-all platform's one subscription. It **skips event classes nobody listens to** with one map lookup.
final class CatchAllChannel<B> extends Channel implements EventSink<B> {

    private final @NotNull CatchAllBinding<B> binding;
    private final @NotNull Class<B> baseType;
    private final @NotNull Map<Class<?>, Integer> counts = new HashMap<>();
    private volatile @NotNull Listened listened = Listened.of(Set.of());

    CatchAllChannel(@NotNull EventHub hub, @NotNull Consumer<Channel> forget, @NotNull CatchAllBinding<B> binding,
            @NotNull Class<B> baseType) {
        super(hub, forget);
        this.binding = Objects.requireNonNull(binding, "binding");
        this.baseType = Objects.requireNonNull(baseType, "baseType");
    }

    @Override
    protected @NotNull AutoCloseable bind() throws Exception {
        return Objects.requireNonNull(binding.bind(this), "The bridge returned no subscription");
    }

    @Override
    protected void retained(@NotNull Class<?> type) {
        if (counts.merge(type, 1, Integer::sum) == 1) {
            listened = Listened.of(counts.keySet());
        }
    }

    @Override
    protected void released(@NotNull Class<?> type) {
        if (counts.merge(type, -1, Integer::sum) == 0) {
            counts.remove(type);
            listened = Listened.of(counts.keySet());
        }
    }

    @Override
    public boolean listensTo(@NotNull Class<?> eventClass) {
        return !isClosed() && listened.includes(Objects.requireNonNull(eventClass, "eventClass"));
    }

    @Override
    public void accept(@NotNull B event) {
        if (listensTo(event.getClass())) {
            deliver(event);
        }
    }

    @Override
    protected @NotNull String describe() {
        return baseType.getName();
    }

    /// The listened classes, with each event class's answer remembered until they change.
    private record Listened(@NotNull Set<Class<?>> types, @NotNull Map<Class<?>, Boolean> answers) {

        static @NotNull Listened of(@NotNull Set<Class<?>> types) {
            return new Listened(Set.copyOf(types), new ConcurrentHashMap<>());
        }

        boolean includes(@NotNull Class<?> eventClass) {
            return answers.computeIfAbsent(eventClass, this::matches);
        }

        private boolean matches(@NotNull Class<?> eventClass) {
            for (Class<?> type : types) {
                if (type.isAssignableFrom(eventClass)) {
                    return true;
                }
            }
            return false;
        }
    }
}
