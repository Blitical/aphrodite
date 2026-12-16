package dev.blitical.aphrodite.core;

import dev.blitical.aphrodite.Aphrodite;
import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.core.reactive.paper.PaperReactive;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/// Starts and stops Aphrodite **inside your own plugin** (the shaded setup).
///
/// - Call [#start(Plugin)] in `onEnable` and [#close()] in `onDisable`.
/// - The standalone Aphrodite plugin uses this exact class too.
public final class AphroditeRuntime implements AutoCloseable {

    private final @NotNull Aphrodite aphrodite;
    private final @NotNull PaperReactive reactive;
    private final @NotNull AtomicBoolean closed = new AtomicBoolean();

    private AphroditeRuntime(@NotNull Aphrodite aphrodite, @NotNull PaperReactive reactive) {
        this.aphrodite = Objects.requireNonNull(aphrodite, "aphrodite");
        this.reactive = Objects.requireNonNull(reactive, "reactive");
    }

    public static @NotNull AphroditeRuntime start(@NotNull Plugin host) {
        Objects.requireNonNull(host, "host");
        PaperReactive reactive = new PaperReactive(host);
        Aphrodite aphrodite = new AphroditeCore(AphroditeBuildConstants.VERSION, host, reactive);

        AphroditeProvider.register(aphrodite);
        host.getServer().getServicesManager().register(Aphrodite.class, aphrodite, host, ServicePriority.Normal);
        return new AphroditeRuntime(aphrodite, reactive);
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
        reactive.close();
    }
}
