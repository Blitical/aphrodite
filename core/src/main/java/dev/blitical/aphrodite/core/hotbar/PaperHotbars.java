package dev.blitical.aphrodite.core.hotbar;

import dev.blitical.aphrodite.core.inventory.window.MapIds;
import dev.blitical.aphrodite.core.packet.PacketFeatures;
import dev.blitical.aphrodite.core.packet.PacketHooks;
import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import dev.blitical.aphrodite.hotbar.HotbarScreen;
import dev.blitical.aphrodite.hotbar.Hotbars;
import dev.blitical.aphrodite.inventory.display.ClientDisplay;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.Reactive;
import dev.blitical.aphrodite.reactive.Scope;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Opens hotbar screens on each viewer's own thread, **one per viewer**.
///
/// Switching hotbars is never nested: a hotbar opened while one is closing or setting up, like from its close
/// handler, waits a tick and then replaces it.
public final class PaperHotbars implements Hotbars {

    private final @NotNull Plugin host;
    private final @NotNull Reactive reactive;
    private final @NotNull PacketFeatures packets;
    private final @NotNull MapIds mapIds;
    private final @NotNull Map<UUID, HotbarSession> sessions = new ConcurrentHashMap<>();
    private final @NotNull Set<UUID> switching = ConcurrentHashMap.newKeySet();
    private final @NotNull Listener listener = new HotbarListener(this);
    private volatile boolean shuttingDown;

    /// @param mapIds the map ids inventory screens take theirs from too
    public PaperHotbars(@NotNull Plugin host, @NotNull Reactive reactive, @NotNull PacketFeatures packets,
            @NotNull MapIds mapIds) {
        this.host = Objects.requireNonNull(host, "host");
        this.reactive = Objects.requireNonNull(reactive, "reactive");
        this.packets = Objects.requireNonNull(packets, "packets");
        this.mapIds = Objects.requireNonNull(mapIds, "mapIds");
    }

    /// The listener that locks open hotbars. Register it once with the host plugin.
    public @NotNull Listener listener() {
        return listener;
    }

    @Override
    public void open(@NotNull HotbarScreen screen, @NotNull Player viewer) {
        Objects.requireNonNull(screen, "screen");
        Objects.requireNonNull(viewer, "viewer");
        if (shuttingDown) {
            throw new IllegalStateException("Aphrodite is shutting down and no longer opens hotbars");
        }
        PacketHooks hooks = packets.require();

        Domain domain = reactive.domain(viewer);
        HotbarSession current = sessions.get(viewer.getUniqueId());
        boolean busy = current != null && current.isDispatching() || switching.contains(viewer.getUniqueId());
        if (domain.isOwnerThread() && !busy) {
            openNow(screen, viewer, hooks);
            return;
        }

        // Replacing the hotbar inside one of its own handlers waits a tick, like closing it does.
        Runnable opening = () -> {
            try {
                openNow(screen, viewer, hooks);
            } catch (RuntimeException exception) {
                host.getLogger().log(Level.SEVERE, "Could not open a hotbar for " + viewer.getName(), exception);
            }
        };
        if (domain.isOwnerThread()) {
            domain.executeLater(1, opening);
        } else {
            domain.execute(opening);
        }
    }

    @Override
    public void close(@NotNull Player viewer) {
        Objects.requireNonNull(viewer, "viewer");
        Domain domain = reactive.domain(viewer);
        if (domain.isOwnerThread()) {
            closeNow(viewer, CloseReason.PLUGIN);
        } else {
            domain.execute(() -> closeNow(viewer, CloseReason.PLUGIN));
        }
    }

    @Override
    public boolean isOpen(@NotNull Player viewer) {
        return sessions.containsKey(viewer.getUniqueId());
    }

    /// The hotbar `viewer` has open, or null. Viewer's thread.
    @Nullable HotbarSession session(@NotNull Player viewer) {
        return sessions.get(viewer.getUniqueId());
    }

    void forget(@NotNull HotbarSession session) {
        sessions.remove(session.viewer().getUniqueId(), session);
    }

    void closeNow(@NotNull Player viewer, @NotNull CloseReason reason) {
        HotbarSession session = sessions.get(viewer.getUniqueId());
        if (session != null) {
            session.close(reason);
        }
    }

    /// Closes every hotbar, and runs `allClosed` once **each of them gave the real hotbar back** or its viewer is gone.
    ///
    /// - **Viewers this thread owns** close right away, which is always true on Paper.
    /// - **Other viewers, host still enabled** (Folia): each closes on its viewer's own scheduler.
    /// - **Other viewers, host already disabled:** schedulers refuse tasks, so they only stop being drawn over and
    ///   are logged. Their clients keep showing the drawn items until the server next sends their hotbar.
    public void shutdown(@NotNull Runnable allClosed) {
        Objects.requireNonNull(allClosed, "allClosed");
        shuttingDown = true;
        List<HotbarSession> open = List.copyOf(sessions.values());
        AtomicInteger remaining = new AtomicInteger(open.size() + 1);
        Runnable done = () -> {
            if (remaining.decrementAndGet() == 0) {
                allClosed.run();
            }
        };

        for (HotbarSession session : open) {
            Player viewer = session.viewer();
            if (host.getServer().isOwnedByCurrentRegion(viewer)) {
                closeSafely(session);
                done.run();
            } else if (host.isEnabled()) {
                ScheduledTask task = viewer.getScheduler().run(host, ignored -> {
                    closeSafely(session);
                    done.run();
                }, () -> {
                    session.abandon();
                    done.run();
                });
                if (task == null) {
                    session.abandon();
                    done.run();
                }
            } else {
                host.getLogger().warning("Could not give " + viewer.getName() + " their hotbar back during shutdown: "
                        + "their region is not owned by this thread");
                session.abandon();
                done.run();
            }
        }
        done.run();
    }

    private void closeSafely(@NotNull HotbarSession session) {
        try {
            session.close(CloseReason.SHUTDOWN);
        } catch (RuntimeException exception) {
            host.getLogger().log(Level.WARNING, "Could not close the hotbar of " + session.viewer().getName(),
                    exception);
            session.abandon();
        }
    }

    private void openNow(@NotNull HotbarScreen screen, @NotNull Player viewer, @NotNull PacketHooks hooks) {
        if (shuttingDown || !viewer.isOnline() || viewer.isDead()) {
            return;
        }
        UUID id = viewer.getUniqueId();
        if (!switching.add(id)) {
            reactive.domain(viewer).executeLater(1, () -> openNow(screen, viewer, hooks));
            return;
        }

        try {
            closeNow(viewer, CloseReason.OPENED_OTHER);
            Scope scope = reactive.rootScope(reactive.domain(viewer));
            scope.provide(ClientDisplay.KEY, new HotbarClientDisplay(viewer, hooks, mapIds));
            HotbarSession session = HotbarSession.open(this, scope, hooks, screen, viewer);
            if (!session.isClosed()) {
                sessions.put(id, session);
            }
        } finally {
            switching.remove(id);
        }
    }
}
