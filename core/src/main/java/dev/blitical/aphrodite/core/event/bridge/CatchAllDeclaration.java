package dev.blitical.aphrodite.core.event.bridge;

import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.bridge.CatchAllBinding;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A catch-all platform: **one channel for all its events**. Listen options don't apply.
final class CatchAllDeclaration<B> implements Declaration {

    private final @NotNull Class<B> baseType;
    private final @NotNull CatchAllBinding<B> binding;
    private @Nullable CatchAllChannel<B> open;

    CatchAllDeclaration(@NotNull Class<B> baseType, @NotNull CatchAllBinding<B> binding) {
        this.baseType = Objects.requireNonNull(baseType, "baseType");
        this.binding = Objects.requireNonNull(binding, "binding");
    }

    @Override
    public @NotNull Class<B> baseType() {
        return baseType;
    }

    @Override
    public @NotNull Channel channel(@NotNull EventHub hub, @NotNull Class<?> type, @NotNull ListenOptions options) {
        CatchAllChannel<B> current = open;
        if (current != null) {
            return current;
        }

        CatchAllChannel<B> created = new CatchAllChannel<>(hub, this::forget, binding, baseType);
        open = created;
        return created;
    }

    @Override
    public void closeAll() {
        CatchAllChannel<B> current = open;
        open = null;
        if (current != null) {
            current.close();
        }
    }

    private void forget(@NotNull Channel closed) {
        if (open == closed) {
            open = null;
        }
    }
}
