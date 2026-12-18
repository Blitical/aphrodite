package dev.blitical.aphrodite.reactive;

import java.util.Objects;
import org.jetbrains.annotations.NotNull;

record ConstantSignal<T>(@NotNull T value) implements Signal<T> {

    ConstantSignal {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public @NotNull T get() {
        return value;
    }

    @Override
    public @NotNull T peek() {
        return value;
    }
}
