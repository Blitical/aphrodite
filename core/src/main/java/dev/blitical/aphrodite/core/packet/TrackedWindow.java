package dev.blitical.aphrodite.core.packet;

import java.util.Objects;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/// The window a player's client shows, **as last sent to it**. Written on the player's network thread, read anywhere.
///
/// @param containerId the window's id, which every click on it carries
/// @param type        the menu type's protocol id
/// @param title       the title as the client got it, already translated
/// @param stateId     the last state id sent with the window's slots. A click carrying another one was made on a view
///                    the client hadn't updated yet.
record TrackedWindow(int containerId, int type, @NotNull Component title, int stateId) {

    TrackedWindow {
        Objects.requireNonNull(title, "title");
    }

    @NotNull TrackedWindow withTitle(@NotNull Component shown) {
        return new TrackedWindow(containerId, type, shown, stateId);
    }

    @NotNull TrackedWindow withStateId(int sent) {
        return sent == stateId ? this : new TrackedWindow(containerId, type, title, sent);
    }
}
