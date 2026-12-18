package dev.blitical.aphrodite.testkit.defaults.ticTacToe;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.pane.SwitchPane;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.reactive.time.Flash;
import dev.blitical.aphrodite.testkit.defaults.ticTacToe.TicTacToeLobby.Seat;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// One player's dropper screen for a [TicTacToeGame].
///
/// - It shows the [LoadingPane] until the opponent joins, then the board.
/// - When the game ends, a "completed" flash puts the result in the title for 3 seconds, then closes the screen.
final class TicTacToeScreen {

    private static final long RESULT_TICKS = 3 * 20;

    private TicTacToeScreen() {
    }

    static @NotNull InventoryScreen create(@NotNull Seat seat, @NotNull TicTacToeLobby lobby) {
        Objects.requireNonNull(seat, "seat");
        Objects.requireNonNull(lobby, "lobby");
        TicTacToeGame game = seat.game();
        Mark mark = seat.mark();
        Component baseTitle = Component.text("Tic Tac Toe - you are " + mark);

        return InventoryScreen.dropper(baseTitle, ui -> {
            Flash<Component> completed = ui.flash(RESULT_TICKS);
            completed.onFinish(ui::close);
            ui.title(ui.computed(() -> completed.get().orElse(baseTitle)));
            ui.effect(() -> game.outcome().get().ifPresent(outcome -> completed.show(resultTitle(outcome, mark))));

            ui.pane(SwitchPane.when(game.started(), board(game, mark), LoadingPane.create()));
            // Runs exactly once however the screen ends, even if another plugin refused to open it.
            ui.onCleanup(() -> {
                lobby.cancel(game);
                game.leave(mark);
            });
        });
    }

    private static @NotNull Pane<ItemCell> board(@NotNull TicTacToeGame game, @NotNull Mark mark) {
        return canvas -> {
            for (int cell = 0; cell < TicTacToeGame.CELLS; cell++) {
                int index = cell;
                Signal<ItemStack> icon = canvas.computed(() -> icon(game.board().get().get(index),
                        game.turn().get() == mark && game.outcome().get().isEmpty(), mark));
                canvas.set(index % 3, index / 3, Item.of(icon).with(Item.onClick(click -> game.play(mark, index))));
            }
        };
    }

    private static @NotNull ItemStack icon(@NotNull Mark placed, boolean myTurn, @NotNull Mark mark) {
        return switch (placed) {
            case X -> named(Material.RED_WOOL, Component.text("X", NamedTextColor.RED));
            case O -> named(Material.BLUE_WOOL, Component.text("O", NamedTextColor.BLUE));
            case EMPTY -> myTurn
                    ? named(Material.LIME_STAINED_GLASS_PANE, Component.text("Click to place your " + mark,
                            NamedTextColor.GREEN))
                    : named(Material.LIGHT_GRAY_STAINED_GLASS_PANE, Component.text("Waiting for "
                            + mark.opponent() + "...", NamedTextColor.GRAY));
        };
    }

    private static @NotNull Component resultTitle(@NotNull Outcome outcome, @NotNull Mark mark) {
        if (outcome.ending() == Outcome.Ending.DRAW) {
            return Component.text("It's a draw!");
        }
        if (outcome.winner() != mark) {
            return Component.text("You lost!");
        }
        return outcome.ending() == Outcome.Ending.FORFEIT
                ? Component.text("You won! Opponent Forfeited!")
                : Component.text("You won! 3 in a row!");
    }

    private static @NotNull ItemStack named(@NotNull Material material, @NotNull Component name) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(meta -> meta.displayName(name));
        return item;
    }
}
