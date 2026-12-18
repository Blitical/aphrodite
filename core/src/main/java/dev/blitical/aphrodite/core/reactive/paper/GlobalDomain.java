package dev.blitical.aphrodite.core.reactive.paper;

import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.reactive.time.Timer;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Objects;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
    protected @Nullable Timer submitLater(@NotNull Runnable task, long delayTicks) {
        if (!plugin.isEnabled()) {
            return null;
        }
        ScheduledTask scheduled = plugin.getServer().getGlobalRegionScheduler()
                .runDelayed(plugin, ignored -> task.run(), delayTicks);
        return scheduled::cancel;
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
