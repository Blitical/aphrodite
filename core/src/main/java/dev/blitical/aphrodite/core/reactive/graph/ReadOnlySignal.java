package dev.blitical.aphrodite.core.reactive.graph;

import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

final class ReadOnlySignal<T> implements Signal<T> {

    private final @NotNull Signal<T> source;

    ReadOnlySignal(@NotNull Signal<T> source) {
        this.source = Objects.requireNonNull(source, "source");
    }

    @Override
    public @NotNull T get() {
        return source.get();
    }

    @Override
    public @NotNull T peek() {
        return source.peek();
    }
}
