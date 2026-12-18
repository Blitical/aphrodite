package dev.blitical.aphrodite.core.inventory.flow;

import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import dev.blitical.aphrodite.inventory.flow.ScreenOptions;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.function.LongSupplier;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Decides whether a screen **must open again** instead of closing. Viewer's thread only.
///
/// - Only closes the player makes are held back, plus closes by other plugins under a strict lock.
/// - A screen that keeps getting closed, like by a plugin closing every window, **gives up** after a few quick
///   reopens, so the two never fight forever.
public final class CloseLock {

    /// Players with it can always close a screen.
    public static final @NotNull String BYPASS_PERMISSION = "aphrodite.bypass.lock";

    private static final int MAX_QUICK_REOPENS = 5;
    private static final long QUICK_TICKS = 40;

    private final @NotNull MutableSignal<Signal<Boolean>> closable;
    private final boolean strict;
    private final @NotNull LongSupplier clock;
    private final long @NotNull [] reopenedAt = new long[MAX_QUICK_REOPENS];
    private int reopens;

    public CloseLock(@NotNull Scope scope, @NotNull ScreenOptions options, @NotNull LongSupplier clock) {
        Objects.requireNonNull(options, "options");
        this.closable = scope.signal(Signal.constant(options.closable()));
        this.strict = options.strictLock();
        this.clock = Objects.requireNonNull(clock, "clock");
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

    /// Counts one reopen. **False once the screen was reopened too often too quickly**, so it should close instead.
    public boolean tryReopen() {
        long now = clock.getAsLong();
        int slot = reopens % MAX_QUICK_REOPENS;
        if (reopens >= MAX_QUICK_REOPENS && now - reopenedAt[slot] < QUICK_TICKS) {
            return false;
        }
        reopenedAt[slot] = now;
        reopens++;
        return true;
    }
}
