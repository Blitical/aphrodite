package dev.blitical.aphrodite.core.inventory.input;

import dev.blitical.aphrodite.reactive.Scope;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// The screen a [SessionTextInput] asks for. Viewer's thread only.
public interface InputHost {

    @NotNull Player viewer();

    @NotNull Scope scope();

    /// Runs `action` once the screen may change windows, **if it is still the screen on top**. Otherwise runs
    /// `refused`.
    void ask(@NotNull Runnable action, @NotNull Runnable refused);

    /// Closes the window and pauses the screen while the viewer types.
    ///
    /// @return whether it paused. If not, there is nothing to ask over.
    boolean pauseForInput();

    /// Shows the screen again after the viewer typed, unless it ended meanwhile.
    void resumeAfterInput();
}
