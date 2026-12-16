package dev.blitical.aphrodite.core;

import dev.blitical.aphrodite.Aphrodite;
import dev.blitical.aphrodite.AphroditeProvider;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owns the lifecycle of an {@link Aphrodite} instance. Shading plugins start one in {@code onEnable} and close it in
 * {@code onDisable}; the standalone Aphrodite plugin does exactly the same.
 */
public final class AphroditeRuntime implements AutoCloseable {

    private final @NotNull Aphrodite aphrodite;
    private final @NotNull AtomicBoolean closed = new AtomicBoolean();

    private AphroditeRuntime(@NotNull Aphrodite aphrodite) {
        this.aphrodite = Objects.requireNonNull(aphrodite, "aphrodite");
    }

    public static @NotNull AphroditeRuntime start(@NotNull Plugin host) {
        Objects.requireNonNull(host, "host");
        Aphrodite aphrodite = new AphroditeCore(AphroditeBuildConstants.VERSION, host);

        AphroditeProvider.register(aphrodite);
        host.getServer().getServicesManager().register(Aphrodite.class, aphrodite, host, ServicePriority.Normal);
        return new AphroditeRuntime(aphrodite);
    }

    public @NotNull Aphrodite aphrodite() {
        return aphrodite;
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }

        aphrodite.host().getServer().getServicesManager().unregister(Aphrodite.class, aphrodite);
        AphroditeProvider.unregister(aphrodite);
    }
}
