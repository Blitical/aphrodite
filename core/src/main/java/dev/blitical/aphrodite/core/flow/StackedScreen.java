package dev.blitical.aphrodite.core.flow;

import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One open screen **in a viewer's stack**, whatever shows it: an inventory window or a dialog.
///
/// - Each screen points at the one below. Only the screen on top navigates, see [#ask(Runnable, Runnable)].
/// - **Paused** means another screen shows over it. Its scope lives on until the player comes back or the stack ends.
/// - A screen that heard a [dev.blitical.aphrodite.event.lifecycle.ScreenPauseEvent] hears **exactly one**
///   [dev.blitical.aphrodite.event.lifecycle.ScreenResumeEvent] when it shows again, so waits for a pushed screen
///   end even when it goes back without a result.
/// - Its scope provides [dev.blitical.aphrodite.flow.ScreenNavigator#KEY], so its elements can navigate.
/// - Viewer's thread only.
public interface StackedScreen {

    @NotNull Player viewer();

    @NotNull Scope scope();

    /// How many screens are below this one: 0 for a screen opened on its own.
    int depth();

    /// The screen below this one, or null.
    @Nullable StackedScreen parent();

    /// Takes what this screen finishes with, or null if nobody asked.
    @Nullable Consumer<Object> resultSink();

    /// Whether it ended, or is ending.
    boolean isClosed();

    /// The nearest screen below this one that hasn't ended, or null. A paused screen can end on its own, so the stack
    /// skips it.
    default @Nullable StackedScreen openBelow() {
        StackedScreen below = parent();
        while (below != null && below.isClosed()) {
            below = below.parent();
        }
        return below;
    }

    /// Runs a navigation `action` now, or on the next tick inside one of this screen's events, where changing what
    /// shows is unsafe.
    ///
    /// **Only the screen on top navigates**, one step at a time: a screen that paused, ended or is navigating already
    /// runs `refused` instead, so two pushes from one click open one screen.
    void ask(@NotNull Runnable action, @NotNull Runnable refused);

    /// Like [#ask(Runnable, Runnable)], without telling anyone when it is refused.
    default void navigate(@NotNull Runnable action) {
        ask(action, () -> {
        });
    }

    /// Runs `opening`, during which another screen showing over this one **pauses it** instead of ending it.
    ///
    /// Once `opening` showed the other screen, this one **must be paused**, even if that screen showed without
    /// replacing this one by itself, like a dialog over a window.
    ///
    /// @param announce whether this screen hears that it paused, and freezes if it asked to
    /// @return what `opening` returned: whether the other screen shows
    boolean giveWay(boolean announce, @NotNull BooleanSupplier opening);

    /// Shows this screen again if it paused for an opening that then failed. If that fails too, **the stack ends**,
    /// since nothing else could show.
    void restore();

    /// Brings this paused screen back over whatever the viewer looks at, with the same state.
    ///
    /// @return whether it shows again
    boolean resume();

    /// Ends this paused screen without touching the screens below, because navigation skips past it.
    void endPaused();

    /// Ends this screen because the one above it ended for `reason`, and so on down the stack.
    void endStack(@NotNull CloseReason reason);

    /// Closes this screen, now or on the next tick inside one of its events.
    void close();
}
