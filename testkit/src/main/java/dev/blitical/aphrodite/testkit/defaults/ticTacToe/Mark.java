package dev.blitical.aphrodite.testkit.defaults.ticTacToe;

import org.jetbrains.annotations.NotNull;

/// What a board cell holds.
public enum Mark {
    EMPTY,
    X,
    O;

    /// The other player's mark.
    ///
    /// @throws IllegalStateException for [#EMPTY]
    public @NotNull Mark opponent() {
        return switch (this) {
            case X -> O;
            case O -> X;
            case EMPTY -> throw new IllegalStateException("An empty cell has no opponent");
        };
    }
}
