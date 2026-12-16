package dev.blitical.aphrodite;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

public final class AphroditeProvider {

    private static final @NotNull AtomicReference<Aphrodite> INSTANCE = new AtomicReference<>();

    private AphroditeProvider() {
    }

    public static @NotNull Aphrodite get() {
        Aphrodite aphrodite = INSTANCE.get();
        if (aphrodite == null) {
            throw new IllegalStateException(
                    "Aphrodite is not running: install the Aphrodite plugin or start a shaded AphroditeRuntime");
        }
        return aphrodite;
    }

    public static @NotNull Optional<Aphrodite> find() {
        return Optional.ofNullable(INSTANCE.get());
    }

    @ApiStatus.Internal
    public static void register(@NotNull Aphrodite aphrodite) {
        Objects.requireNonNull(aphrodite, "aphrodite");
        if (!INSTANCE.compareAndSet(null, aphrodite)) {
            throw new IllegalStateException("Aphrodite is already registered by " + INSTANCE.get().host().getName());
        }
    }

    @ApiStatus.Internal
    public static void unregister(@NotNull Aphrodite aphrodite) {
        Objects.requireNonNull(aphrodite, "aphrodite");
        INSTANCE.compareAndSet(aphrodite, null);
    }
}
