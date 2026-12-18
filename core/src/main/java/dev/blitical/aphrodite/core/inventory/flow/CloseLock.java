package dev.blitical.aphrodite.core.inventory.flow;

import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import dev.blitical.aphrodite.inventory.flow.ScreenOptions;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Decides whether a screen **must open again** instead of closing. Viewer's thread only.
///
/// - Only closes the player makes are held back, plus closes by other plugins under a strict lock.
/// - A screen that keeps getting closed, like by a plugin closing every window, **gives up** after a few reopens in a
///   row, so the two never fight forever. Staying open for a while starts the count over.
public final class CloseLock {

    /// Players with it can always close a screen.
    public static final @NotNull String BYPASS_PERMISSION = "aphrodite.bypass.lock";

    private static final int MAX_REOPENS_IN_A_ROW = 5;
    private static final long STABLE_TICKS = 100;

    private final @NotNull Scope scope;
    private final @NotNull MutableSignal<Signal<Boolean>> closable;
    private final boolean strict;
    private int reopens;
    private int generation;

    public CloseLock(@NotNull Scope scope, @NotNull ScreenOptions options) {
        this.scope = Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(options, "options");
        this.closable = scope.signal(Signal.constant(options.closable()));
        this.strict = options.strictLock();
    }

    public void closable(@NotNull Signal<Boolean> source) {
        closable.set(Objects.requireNonNull(source, "source"));
    }

    /// Whether closing for `reason` must be undone.
    public boolean holds(@NotNull CloseReason reason, @NotNull Player viewer) {
        boolean lockable = switch (reason) {
            case PLAYER -> true;
            case PLUGIN, OPENED_OTHER, UNKNOWN -> strict;
            case SCREEN, DISCONNECT, DEATH, TELEPORT, UNUSABLE, SHUTDOWN -> false;
        };
        return lockable && !closable.peek().peek() && !viewer.hasPermission(BYPASS_PERMISSION);
    }

    /// Whether the player can't close the screen themselves right now. **Tracked**, so an effect follows it.
    public boolean locksPlayer(@NotNull Player viewer) {
        return !closable.get().get() && !viewer.hasPermission(BYPASS_PERMISSION);
    }

    /// Counts one reopen. **False once the screen was reopened too often in a row**, so it should close instead.
    public boolean tryReopen() {
        if (reopens >= MAX_REOPENS_IN_A_ROW) {
            return false;
        }
        reopens++;
        generation++;
        return true;
    }

    /// Marks the screen as showing again. If it then stays open for a few seconds of game ticks, the count starts
    /// over.
    public void reopened() {
        int expected = generation;
        scope.timeout(STABLE_TICKS, () -> {
            if (generation == expected) {
                reopens = 0;
            }
        });
    }
}
