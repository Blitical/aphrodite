package dev.blitical.aphrodite.testkit.defaults.ticTacToe;

import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One match, **shared by both players' screens**.
///
/// - The rules run on plain fields under a lock, because the two players may click from different threads on Folia.
///   Each change is then published to signals, which both screens read.
/// - The signals live in a child of [dev.blitical.aphrodite.Aphrodite#shared()], closed once both players left.
public final class TicTacToeGame {

    public static final int CELLS = 9;

    private static final int @NotNull [] @NotNull [] LINES = {
            {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
            {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
            {0, 4, 8}, {2, 4, 6}
    };

    private final @NotNull UUID host;
    private final @NotNull Scope scope;
    private final @NotNull MutableSignal<List<Mark>> board;
    private final @NotNull MutableSignal<Mark> turn;
    private final @NotNull MutableSignal<Boolean> started;
    private final @NotNull MutableSignal<Optional<Outcome>> outcome;

    private final @NotNull Mark @NotNull [] cells = new Mark[CELLS];
    private @NotNull Mark next = Mark.X;
    private @Nullable Outcome result;
    private boolean begun;
    private final @NotNull EnumSet<Mark> seated = EnumSet.of(Mark.X);

    /// A game waiting for an opponent, with `host` playing [Mark#X].
    public TicTacToeGame(@NotNull UUID host) {
        this.host = Objects.requireNonNull(host, "host");
        Arrays.fill(cells, Mark.EMPTY);
        this.scope = AphroditeProvider.get().shared().child();
        this.board = scope.signal(List.of(cells));
        this.turn = scope.signal(next);
        this.started = scope.signal(false);
        this.outcome = scope.signal(Optional.empty());
    }

    public @NotNull UUID host() {
        return host;
    }

    public @NotNull Signal<List<Mark>> board() {
        return board;
    }

    public @NotNull Signal<Mark> turn() {
        return turn;
    }

    /// Whether the opponent joined.
    public @NotNull Signal<Boolean> started() {
        return started;
    }

    public @NotNull Signal<Optional<Outcome>> outcome() {
        return outcome;
    }

    /// Adds the opponent, who plays [Mark#O]. **False if the game already started or ended.**
    public synchronized boolean join() {
        if (begun || seated.isEmpty()) {
            return false;
        }
        begun = true;
        seated.add(Mark.O);
        started.set(true);
        return true;
    }

    /// Places `mark` in `cell` if it is that mark's turn and the cell is free. Anything else is ignored.
    public synchronized void play(@NotNull Mark mark, int cell) {
        if (!begun || result != null || mark != next || cells[cell] != Mark.EMPTY) {
            return;
        }
        cells[cell] = mark;
        board.set(List.of(cells));

        if (hasLine(mark)) {
            finish(new Outcome(mark, Outcome.Ending.THREE_IN_A_ROW));
        } else if (Arrays.stream(cells).noneMatch(Mark.EMPTY::equals)) {
            finish(new Outcome(Mark.EMPTY, Outcome.Ending.DRAW));
        } else {
            next = mark.opponent();
            turn.set(next);
        }
    }

    /// Called when `mark`'s screen closes. **Leaving a running game forfeits it.** Leaving twice does nothing.
    public synchronized void leave(@NotNull Mark mark) {
        if (!seated.remove(mark)) {
            return;
        }
        if (begun && result == null) {
            finish(new Outcome(mark.opponent(), Outcome.Ending.FORFEIT));
        }
        if (seated.isEmpty()) {
            scope.close();
        }
    }

    private void finish(@NotNull Outcome ending) {
        result = ending;
        outcome.set(Optional.of(ending));
    }

    private boolean hasLine(@NotNull Mark mark) {
        for (int[] line : LINES) {
            if (cells[line[0]] == mark && cells[line[1]] == mark && cells[line[2]] == mark) {
                return true;
            }
        }
        return false;
    }
}
