package dev.blitical.aphrodite.core.event.bridge;

import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.bridge.EventSubscription;
import dev.blitical.aphrodite.event.bridge.PerEventBinding;
import java.util.Objects;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/// A per-event platform's subscription to **one event class and group**.
final class PerEventChannel<B, E extends B> extends Channel implements EventSubscription<E> {

    private final @NotNull PerEventBinding<B> binding;
    private final @NotNull Class<E> eventClass;
    private final @NotNull ListenOptions options;

    PerEventChannel(@NotNull EventHub hub, @NotNull Consumer<Channel> forget, @NotNull PerEventBinding<B> binding,
            @NotNull Class<E> eventClass, @NotNull ListenOptions options) {
        super(hub, forget);
        this.binding = Objects.requireNonNull(binding, "binding");
        this.eventClass = Objects.requireNonNull(eventClass, "eventClass");
        this.options = Objects.requireNonNull(options, "options");
    }

    @Override
    protected @NotNull AutoCloseable bind() throws Exception {
        return Objects.requireNonNull(binding.bind(this), "The bridge returned no subscription");
    }

    @Override
    public @NotNull Class<E> eventClass() {
        return eventClass;
    }

    @Override
    public @NotNull ListenOptions options() {
        return options;
    }

    @Override
    public void accept(@NotNull E event) {
        deliver(Objects.requireNonNull(event, "event"));
    }

    @Override
    protected @NotNull String describe() {
        return eventClass.getName() + " at " + options;
    }
}
