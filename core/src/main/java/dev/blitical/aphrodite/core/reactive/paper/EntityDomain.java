package dev.blitical.aphrodite.core.reactive.paper;

import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.reactive.time.Timer;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A domain that **follows an entity** across regions.
///
/// How retirement is detected:
///
/// - **Only** through the entity scheduler's retired callbacks, never by a thread whose task was refused.
/// - The first callback wins a compare-and-set.
/// - A long-delayed sentinel task makes sure a callback fires even when nothing else is pending.
///
/// Where disposal runs:
///
/// - **Callback fires during one of this domain's runs** (an effect removed its own entity): disposal waits until that
///   outermost run exits, on the same thread.
/// - **Otherwise:** Paper forbids most world access inside retired callbacks, so the winner only hands the domain over.
///   Its contents, user cleanups included, are disposed on the global region thread.
/// - **Either way, cleanups of a retired entity domain must not assume they own nearby world state.**
final class EntityDomain extends ReactiveDomain {

    private static final long SENTINEL_DELAY_TICKS = Integer.MAX_VALUE;

    private final @NotNull Plugin plugin;
    private final @NotNull Entity entity;
    private final @NotNull Consumer<EntityDomain> onRetired;

    EntityDomain(@NotNull Plugin plugin, @NotNull Entity entity, @NotNull Consumer<EntityDomain> onRetired) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.entity = Objects.requireNonNull(entity, "entity");
        this.onRetired = Objects.requireNonNull(onRetired, "onRetired");
    }

    @Override
    public boolean isOwnerThread() {
        return plugin.getServer().isOwnedByCurrentRegion(entity);
    }

    @Override
    protected boolean submit(@NotNull Runnable task) {
        return plugin.isEnabled()
                && entity.getScheduler().run(plugin, ignored -> task.run(), this::retireWithEntity) != null;
    }

    @Override
    protected boolean submit(@NotNull Runnable task, @NotNull Runnable dropped) {
        return plugin.isEnabled() && entity.getScheduler().run(plugin, ignored -> task.run(), () -> {
            retireWithEntity();
            dropped.run();
        }) != null;
    }

    @Override
    protected @Nullable Timer submitLater(@NotNull Runnable task, long delayTicks) {
        if (!plugin.isEnabled()) {
            return null;
        }
        ScheduledTask scheduled = entity.getScheduler()
                .runDelayed(plugin, ignored -> task.run(), this::retireWithEntity, delayTicks);
        return scheduled == null ? null : scheduled::cancel;
    }

    @Override
    protected void reportError(@NotNull Throwable error) {
        plugin.getLogger().log(Level.SEVERE, "Uncaught exception in the reactive domain of " + entity, error);
    }

    @NotNull Entity entity() {
        return entity;
    }

    void watch() {
        if (isRetired() || !plugin.isEnabled()) {
            return;
        }
        boolean scheduled = entity.getScheduler()
                .execute(plugin, this::watch, this::retireWithEntity, SENTINEL_DELAY_TICKS);
        if (!scheduled) {
            retireWithEntity();
        }
    }

    private void retireWithEntity() {
        if (!beginRetirement()) {
            return;
        }
        onRetired.accept(this);
        if (deferDisposalWhileRunning()) {
            return;
        }

        if (plugin.isEnabled()) {
            plugin.getServer().getGlobalRegionScheduler().execute(plugin, this::disposeContents);
        } else {
            disposeContents();
        }
    }

    @Override
    public @NotNull String toString() {
        return "EntityDomain[" + entity.getUniqueId() + "]";
    }
}
