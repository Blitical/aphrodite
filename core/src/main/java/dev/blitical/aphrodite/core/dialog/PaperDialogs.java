package dev.blitical.aphrodite.core.dialog;

import dev.blitical.aphrodite.core.dialog.PaperDialogFactory.ButtonKey;
import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.flow.ScreenStarters;
import dev.blitical.aphrodite.core.inventory.PaperScreens;
import dev.blitical.aphrodite.dialog.DialogScreen;
import dev.blitical.aphrodite.dialog.Dialogs;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.Reactive;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Opens dialog screens on each viewer's own thread, and knows **which dialog each viewer sees**.
///
/// - A viewer sees at most one dialog. Showing another one **displaces** it: it pauses if the new one was pushed over
///   it, and ends otherwise.
/// - Opening a dialog inside one of a screen's own handlers waits a tick, like opening a window does. So does opening
///   one while a dialog closes or gives way, like from its close handler, so the dialogs never show out of order.
public final class PaperDialogs implements Dialogs {

    private final @NotNull Plugin host;
    private final @NotNull Reactive reactive;
    private final @NotNull EventInterest interest;
    private final @NotNull ScreenStarters starters;
    private final @NotNull PaperScreens screens;
    private final @NotNull Map<Long, DialogSession> sessions = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, DialogSession> shown = new ConcurrentHashMap<>();
    private final @NotNull Set<UUID> switching = ConcurrentHashMap.newKeySet();
    private final @NotNull Listener listener = new DialogListener(this);
    private volatile boolean shuttingDown;

    /// Registers how dialogs open on a stack with `starters`.
    ///
    /// @param screens the inventory screens, whose events dialogs wait for before opening
    public PaperDialogs(@NotNull Plugin host, @NotNull Reactive reactive, @NotNull EventInterest interest,
            @NotNull ScreenStarters starters, @NotNull PaperScreens screens) {
        this.host = Objects.requireNonNull(host, "host");
        this.reactive = Objects.requireNonNull(reactive, "reactive");
        this.interest = Objects.requireNonNull(interest, "interest");
        this.starters = Objects.requireNonNull(starters, "starters");
        this.screens = Objects.requireNonNull(screens, "screens");
        starters.register(DialogScreen.class, (screen, viewer, parent, resultSink, displaced, announce) ->
                DialogSession.open(this, screen, viewer, parent, resultSink, displaced, announce));
    }

    /// The listener that hears clicks and notices dialogs going away. Register it once with the host plugin.
    public @NotNull Listener listener() {
        return listener;
    }

    /// @throws IllegalStateException if Aphrodite is shutting down
    @Override
    public void open(@NotNull DialogScreen screen, @NotNull Player viewer) {
        Objects.requireNonNull(screen, "screen");
        Objects.requireNonNull(viewer, "viewer");
        if (shuttingDown) {
            throw new IllegalStateException("Aphrodite is shutting down and no longer opens dialogs");
        }

        Domain domain = reactive.domain(viewer);
        if (domain.isOwnerThread() && !isBusy(viewer)) {
            DialogSession.open(this, screen, viewer, null, null, null, false);
            return;
        }

        Runnable opening = () -> {
            try {
                if (!shuttingDown) {
                    DialogSession.open(this, screen, viewer, null, null, null, false);
                }
            } catch (RuntimeException exception) {
                host.getLogger().log(Level.SEVERE, "Could not open a dialog for " + viewer.getName(), exception);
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
        return shown.containsKey(viewer.getUniqueId());
    }

    /// Delivers `event` to the dialog `viewer` sees, **on the viewer's own thread**. **Any thread.**
    ///
    /// @return whether they see one, so the event went there
    public boolean route(@NotNull Player viewer, @NotNull Object event, @Nullable Target target,
            @Nullable Object channel) {
        DialogSession current = shown.get(viewer.getUniqueId());
        if (current == null) {
            return false;
        }
        Domain domain = reactive.domain(viewer);
        if (domain.isOwnerThread()) {
            current.deliver(event, target, channel, false);
        } else {
            // An event for this dialog must not reach one the viewer opens before the hand-over runs.
            domain.execute(() -> {
                if (shown.get(viewer.getUniqueId()) == current) {
                    current.deliver(event, target, channel, true);
                }
            });
        }
        return true;
    }

    /// Closes every dialog and takes it off its viewer's screen.
    ///
    /// - **Viewers this thread owns** close right away, which is always true on Paper.
    /// - **Other viewers, host still enabled** (Folia): each closes on its viewer's own scheduler, which also takes
    ///   it off their screen if Aphrodite's scopes were disposed first.
    /// - **Other viewers, host already disabled:** schedulers refuse tasks, so their dialog is only taken off their
    ///   screen, which sending a packet allows from any thread. Their screens may not hear the close.
    public void shutdown() {
        shuttingDown = true;
        for (DialogSession session : List.copyOf(sessions.values())) {
            Player viewer = session.viewer();
            if (host.getServer().isOwnedByCurrentRegion(viewer)) {
                shutDownSafely(session);
            } else if (host.isEnabled()) {
                ScheduledTask task = viewer.getScheduler().run(host, ignored -> shutDownSafely(session), null);
                if (task == null) {
                    sessions.remove(session.id(), session);
                }
            } else {
                host.getLogger().warning("Could not close the dialog of " + viewer.getName()
                        + " during shutdown: their region is not owned by this thread, so it is only cleared");
                clearSafely(session);
            }
        }
    }

    @NotNull Reactive reactive() {
        return reactive;
    }

    @NotNull EventInterest interest() {
        return interest;
    }

    @NotNull ScreenStarters starters() {
        return starters;
    }

    void track(@NotNull DialogSession session) {
        sessions.put(session.id(), session);
    }

    void forget(@NotNull DialogSession session) {
        sessions.remove(session.id(), session);
        shown.remove(session.viewer().getUniqueId(), session);
    }

    /// Marks `session` as the dialog its viewer sees, **displacing** the one they saw before and ending inventory
    /// screens waiting for typed text.
    void showing(@NotNull DialogSession session) {
        Player viewer = session.viewer();
        DialogSession previous = shown.put(viewer.getUniqueId(), session);
        transition(viewer, () -> {
            if (previous != null && previous != session) {
                previous.displaced(CloseReason.OPENED_OTHER);
            }
            screens.otherScreenShown(viewer);
        });
    }

    /// Runs `step` of a dialog closing or giving way. Dialogs opened meanwhile wait a tick. Viewer's thread.
    void transition(@NotNull Player viewer, @NotNull Runnable step) {
        boolean outermost = switching.add(viewer.getUniqueId());
        try {
            step.run();
        } finally {
            if (outermost) {
                switching.remove(viewer.getUniqueId());
            }
        }
    }

    void notShowing(@NotNull DialogSession session) {
        shown.remove(session.viewer().getUniqueId(), session);
    }

    /// `player` clicked a button of one of Aphrodite's dialogs. Any thread.
    void clicked(@NotNull Player player, @NotNull ButtonKey key, @Nullable DialogResponseView response) {
        DialogSession session = sessions.get(key.session());
        // Keys can be guessed, so a click only counts from the dialog's own viewer.
        if (session == null || !session.viewer().getUniqueId().equals(player.getUniqueId())) {
            return;
        }
        Domain domain = reactive.domain(player);
        if (domain.isOwnerThread()) {
            session.click(key.version(), key.button(), response);
        } else {
            domain.execute(() -> session.click(key.version(), key.button(), response));
        }
    }

    /// Something else showed over the dialog `viewer` sees, like a window. Viewer's thread.
    void displaced(@NotNull Player viewer) {
        DialogSession current = shown.get(viewer.getUniqueId());
        if (current != null) {
            current.displaced(CloseReason.OPENED_OTHER);
        }
    }

    /// Ends the dialog `viewer` sees, and the screens below it. Viewer's thread.
    void closeNow(@NotNull Player viewer, @NotNull CloseReason reason) {
        DialogSession current = shown.get(viewer.getUniqueId());
        if (current != null) {
            current.closeFor(reason);
        }
    }

    private boolean isBusy(@NotNull Player viewer) {
        DialogSession current = shown.get(viewer.getUniqueId());
        return screens.isHandlingEvent(viewer) || switching.contains(viewer.getUniqueId())
                || current != null && current.isDispatching();
    }

    private void shutDownSafely(@NotNull DialogSession session) {
        try {
            session.shutDown();
        } catch (RuntimeException exception) {
            host.getLogger().log(Level.WARNING, "Could not close the dialog of " + session.viewer().getName(),
                    exception);
            clearSafely(session);
        }
    }

    private void clearSafely(@NotNull DialogSession session) {
        sessions.remove(session.id(), session);
        Player viewer = session.viewer();
        if (shown.remove(viewer.getUniqueId(), session) && viewer.isOnline()) {
            try {
                viewer.closeDialog();
            } catch (RuntimeException exception) {
                host.getLogger().log(Level.WARNING, "Could not clear the dialog of " + viewer.getName(), exception);
            }
        }
    }
}
