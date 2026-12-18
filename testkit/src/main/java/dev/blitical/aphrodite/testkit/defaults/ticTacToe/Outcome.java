package dev.blitical.aphrodite.testkit.defaults.ticTacToe;

import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// How a game ended.
///
/// @param winner the winning mark, or [Mark#EMPTY] for a draw
/// @param ending why the game ended
public record Outcome(@NotNull Mark winner, @NotNull Ending ending) {

    public Outcome {
        Objects.requireNonNull(winner, "winner");
        Objects.requireNonNull(ending, "ending");
    }

    public enum Ending {
        THREE_IN_A_ROW,
        FORFEIT,
        DRAW
    }
}
