package dev.blitical.aphrodite.testkit.defaults.ticTacToe;

import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

/// Two players run it to play each other: **the first waits on a spinner until the second joins.**
@ScenarioInfo(id = "tic-tac-toe", description = "Tic Tac Toe against another player", icon = Material.EMERALD)
public final class TicTacToeScenario implements Scenario {

    private final @NotNull TicTacToeLobby lobby = new TicTacToeLobby();

    @Override
    public void run(@NotNull ScenarioContext context) {
        TicTacToeLobby.Seat seat = lobby.sit(context.player().getUniqueId());
        try {
            TicTacToeScreen.create(seat, lobby).open(context.player());
        } catch (RuntimeException exception) {
            lobby.cancel(seat.game());
            seat.game().leave(seat.mark());
            throw exception;
        }
    }
}
