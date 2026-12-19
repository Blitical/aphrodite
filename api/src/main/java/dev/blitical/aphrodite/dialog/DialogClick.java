package dev.blitical.aphrodite.dialog;

import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// A player **clicked a button of a dialog**. Aimed at that button, so its element hears it first, then the
/// dialog's own handlers.
///
/// - Every input already holds what the player entered when it arrives, so read their signals.
/// - Listen with [Button#onClick(java.util.function.Consumer)] or `on(DialogClick.class, ...)`.
///
/// @param viewer who clicked
/// @param exit whether it was the exit button, which pressing Escape clicks too
/// @param stale whether the dialog changed after the player saw it, so the button may have read differently
public record DialogClick(@NotNull Player viewer, boolean exit, boolean stale) {

    public DialogClick {
        Objects.requireNonNull(viewer, "viewer");
    }
}
