package dev.blitical.aphrodite.core.event;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/// A screen's last-stop handlers, one per event type. Owning thread only.
///
/// The **first registered type that matches** an event handles it, so register specific types before broad ones.
public final class Fallbacks {

    private final @NotNull List<Fallback<?>> fallbacks = new ArrayList<>(2);

    public <E> void set(@NotNull Class<E> type, @NotNull Consumer<? super E> fallback) {
        Fallback<E> entry = new Fallback<>(type, fallback);
        for (int index = 0; index < fallbacks.size(); index++) {
            if (fallbacks.get(index).type == type) {
                fallbacks.set(index, entry);
                return;
            }
        }
        fallbacks.add(entry);
    }

    /// Runs the fallback for `event`, if there is one.
    public void handle(@NotNull Object event) {
        for (int index = 0; index < fallbacks.size(); index++) {
            if (fallbacks.get(index).accept(event)) {
                return;
            }
        }
    }

    private static final class Fallback<E> {

        private final @NotNull Class<E> type;
        private final @NotNull Consumer<? super E> handler;

        private Fallback(@NotNull Class<E> type, @NotNull Consumer<? super E> handler) {
            this.type = Objects.requireNonNull(type, "type");
            this.handler = Objects.requireNonNull(handler, "handler");
        }

        private boolean accept(@NotNull Object event) {
            if (!type.isInstance(event)) {
                return false;
            }
            handler.accept(type.cast(event));
            return true;
        }
    }
}
