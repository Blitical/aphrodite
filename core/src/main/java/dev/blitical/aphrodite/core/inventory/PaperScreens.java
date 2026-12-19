package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.event.ScreenRouter;
import dev.blitical.aphrodite.core.flow.ScreenStarters;
import dev.blitical.aphrodite.core.inventory.input.PendingInputs;
import dev.blitical.aphrodite.core.inventory.window.MapIds;
import dev.blitical.aphrodite.core.packet.PacketFeatures;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Screens;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.Reactive;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Objects;
import java.util.function.LongSupplier;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Opens inventory screens on each viewer's own thread and **guards them until they are really closed**.
///
/// It is also the [ScreenRouter] events reach screens through.
///
/// Render ticks are elapsed 50 ms units of wall-clock time. That works the same on Paper and Folia, but **drifts from
/// real server ticks under lag**.
public final class PaperScreens implements Screens, ScreenRouter {

    private static final long NANOS_PER_TICK = 50_000_000L;
    private static final @NotNull LongSupplier WALL_CLOCK_TICKS = () -> System.nanoTime() / NANOS_PER_TICK;

    private final @NotNull Plugin host;
    private final @NotNull Reactive reactive;
    private final @NotNull ScreenGuard<InventorySession> guard = new ScreenGuard<>();
    private final @NotNull SessionIndex index = new SessionIndex();
    private final @NotNull PendingInputs inputs;
    private final @NotNull MapIds mapIds = new MapIds();
    private final @NotNull Listener listener;
    private final @NotNull SessionEnvironment environment;

    /// Registers how inventory screens open on a stack with `starters`.
    public PaperScreens(@NotNull Plugin host, @NotNull Reactive reactive, @NotNull EventInterest interest,
            @NotNull PacketFeatures packets, @NotNull ScreenStarters starters) {
        this.host = Objects.requireNonNull(host, "host");
        this.reactive = Objects.requireNonNull(reactive, "reactive");
        this.inputs = new PendingInputs(host);
        this.listener = new InventoryListener(guard, index, inputs, mapIds);
        this.environment = new SessionEnvironment(reactive, interest, packets, WALL_CLOCK_TICKS, guard, index,
                inputs, mapIds, starters, host.getLogger());
        starters.register(InventoryScreen.class, (screen, viewer, parent, resultSink, displaced, announce) ->
                InventorySession.open(environment, screen, viewer, parent, resultSink, displaced, announce));
    }

    /// The map ids each player's screens share, hotbars included.
    public @NotNull MapIds mapIds() {
        return mapIds;
    }

    /// The listener that routes inventory events. Register it once with the host plugin.
    public @NotNull Listener listener() {
        return listener;
    }

    /// @throws IllegalStateException if Aphrodite is shutting down
    @Override
    public void open(@NotNull InventoryScreen screen, @NotNull Player viewer) {
        Objects.requireNonNull(screen, "screen");
        Objects.requireNonNull(viewer, "viewer");
        if (guard.isShuttingDown()) {
            throw new IllegalStateException("Aphrodite is shutting down and no longer opens screens");
        }

        Domain domain = reactive.domain(viewer);
        if (domain.isOwnerThread() && !isHandlingEvent(viewer)) {
            InventorySession.open(environment, screen, viewer);
            return;
        }

        // Opening a window while the game handles an event of the current one is unsafe, so that waits a tick.
        Runnable opening = () -> {
            try {
                InventorySession.open(environment, screen, viewer);
            } catch (RuntimeException exception) {
                host.getLogger().log(Level.SEVERE, "Could not open a screen for " + viewer.getName(), exception);
            }
        };
        if (domain.isOwnerThread()) {
            domain.executeLater(1, opening);
        } else {
            domain.execute(opening);
        }
    }

    @Override
    public void route(@NotNull Player viewer, @NotNull Object event, @Nullable Target target,
            @Nullable Object channel) {
        Domain domain = reactive.domain(viewer);
        if (domain.isOwnerThread()) {
            // A window event names its own window, which isn't the open one yet while it opens.
            InventorySession session = event instanceof InventoryEvent windowEvent
                    ? index.find(viewer, windowEvent.getView()) : index.find(viewer);
            if (session != null) {
                session.deliver(event, target, channel, false);
            }
            return;
        }

        // An event for this screen must not reach one the viewer opens before the hand-over runs.
        InventorySession expected = index.latest(viewer);
        if (expected != null) {
            domain.execute(() -> {
                if (index.find(viewer) == expected) {
                    expected.deliver(event, target, channel, true);
                }
            });
        }
    }

    /// Whether the game is in the middle of an event of `viewer`'s screen window, where changing what they look at is
    /// unsafe. **Viewer's thread.**
    public boolean isHandlingEvent(@NotNull Player viewer) {
        InventorySession current = index.find(viewer);
        return current != null && current.isHandlingEvent();
    }

    /// Ends the screens of `viewer` waiting for typed text, because something else took over what they look at, like a
    /// dialog. Otherwise they would come back over it once the text arrives. **Viewer's thread.**
    public void otherScreenShown(@NotNull Player viewer) {
        for (InventorySession session : index.waitingFor(viewer)) {
            if (session.endInput(CloseReason.OPENED_OTHER)) {
                index.remove(session);
                guard.release(session);
            }
        }
    }

    /// Closes every open screen, and runs `allClosed` once **every one of them is really closed**.
    ///
    /// Until then the listener must stay registered: screens still open are denied every click.
    ///
    /// - Each window is **emptied before it closes**, so nothing rendered is handed to the player, even when the
    ///   close listener no longer runs because the host is already disabled.
    /// - **Viewers this thread owns** are closed right away, which is always true on Paper. Their screens hear the
    ///   [dev.blitical.aphrodite.event.lifecycle.CloseReason#SHUTDOWN] close before Aphrodite's scopes are disposed.
    /// - **Other viewers, host still enabled** (Folia): each screen is closed on its viewer's own scheduler. A viewer
    ///   removed first counts as closed. Their scopes may be disposed first, so they may not hear the close.
    /// - **Other viewers, host already disabled:** schedulers refuse tasks, so they are skipped and logged, and their
    ///   screens stay guarded. Close the runtime before the host is disabled, if you can, to avoid that.
    public void shutdown(@NotNull Runnable allClosed) {
        guard.shutdown(this::close, (session, exception) -> host.getLogger().log(Level.WARNING,
                "Could not close the screen of " + session.viewer().getName(), exception), allClosed);
    }

    private void close(@NotNull InventorySession session) {
        Player viewer = session.viewer();
        if (host.getServer().isOwnedByCurrentRegion(viewer)) {
            closeNow(session);
        } else if (host.isEnabled()) {
            ScheduledTask task = viewer.getScheduler().run(host, ignored -> closeNow(session), () -> release(session));
            if (task == null) {
                release(session);
            }
        } else {
            host.getLogger().warning("Could not close the screen of " + viewer.getName()
                    + " during shutdown: its region is not owned by this thread");
        }
    }

    private void closeNow(@NotNull InventorySession session) {
        try {
            session.shutDown();
        } finally {
            release(session);
        }
    }

    private void release(@NotNull InventorySession session) {
        index.remove(session);
        guard.release(session);
    }
}
