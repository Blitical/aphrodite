package dev.blitical.aphrodite.core.reactive.paper;

import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import java.util.Objects;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

final class GlobalDomain extends ReactiveDomain {

    private final @NotNull Plugin plugin;

    GlobalDomain(@NotNull Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public boolean isOwnerThread() {
        return plugin.getServer().isGlobalTickThread();
    }

    @Override
    protected boolean submit(@NotNull Runnable task) {
        if (!plugin.isEnabled()) {
            return false;
        }
        plugin.getServer().getGlobalRegionScheduler().execute(plugin, task);
        return true;
    }

    @Override
    protected void reportError(@NotNull Throwable error) {
        plugin.getLogger().log(Level.SEVERE, "Uncaught exception in the global reactive domain", error);
    }

    @Override
    public @NotNull String toString() {
        return "GlobalDomain";
    }
}
