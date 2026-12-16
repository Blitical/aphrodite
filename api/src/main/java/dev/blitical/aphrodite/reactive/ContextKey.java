package dev.blitical.aphrodite.reactive;

import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// A label for a value that is **shared down a tree of scopes**.
///
/// - Provide the value once with [Scope#provide(ContextKey, Object)], for example a theme on the root scope.
/// - Read it from any scope below with [Scope#use(ContextKey)].
/// - **Keys compare by identity.** Two keys with the same name are still different keys, so keep yours in a
///   `static final` field and reuse it.
///
/// ```java
/// static final ContextKey<Theme> THEME = ContextKey.of("theme", Theme.class);
/// ```
public final class ContextKey<T> {

    private final @NotNull String name;
    private final @NotNull Class<T> type;

    private ContextKey(@NotNull String name, @NotNull Class<T> type) {
        this.name = Objects.requireNonNull(name, "name");
        this.type = Objects.requireNonNull(type, "type");
    }

    public static <T> @NotNull ContextKey<T> of(@NotNull String name, @NotNull Class<T> type) {
        return new ContextKey<>(name, type);
    }

    public @NotNull String name() {
        return name;
    }

    public @NotNull Class<T> type() {
        return type;
    }

    @Override
    public @NotNull String toString() {
        return "ContextKey[" + name + ": " + type.getName() + "]";
    }
}
