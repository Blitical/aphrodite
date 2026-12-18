package dev.blitical.aphrodite.testkit.defaults.ticTacToe;

import java.util.Objects;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Pairs players up: **the first one waits, the next one joins their game.**
public final class TicTacToeLobby {

    private @Nullable TicTacToeGame waiting;

    /// A seat for `player`: the waiting game as [Mark#O], or a new waiting game as [Mark#X].
    public synchronized @NotNull Seat sit(@NotNull UUID player) {
        Objects.requireNonNull(player, "player");
        TicTacToeGame open = waiting;
        if (open != null && !open.host().equals(player) && open.join()) {
            waiting = null;
            return new Seat(open, Mark.O);
        }

        // A host asking again gets a fresh game: opening its screen closes the old one, which then cleans itself up.
        TicTacToeGame created = new TicTacToeGame(player);
        waiting = created;
        return new Seat(created, Mark.X);
    }

    /// Stops offering `game` to new players, if it is still waiting.
    public synchronized void cancel(@NotNull TicTacToeGame game) {
        if (waiting == game) {
            waiting = null;
        }
    }

    /// Where a player sits.
    ///
    /// @param game the game
    /// @param mark the mark they play
    public record Seat(@NotNull TicTacToeGame game, @NotNull Mark mark) {

        public Seat {
            Objects.requireNonNull(game, "game");
            Objects.requireNonNull(mark, "mark");
        }
    }
}
