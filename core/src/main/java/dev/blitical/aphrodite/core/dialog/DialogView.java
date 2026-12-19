package dev.blitical.aphrodite.core.dialog;

import dev.blitical.aphrodite.dialog.BodyCell;
import dev.blitical.aphrodite.dialog.ButtonCell;
import dev.blitical.aphrodite.dialog.DialogInput;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Everything **one showing of a dialog** holds, so a new showing is only sent when something changed.
///
/// @param body the body parts that show, in order
/// @param inputs every field, with the value it shows
/// @param actions the grid's buttons that show, in order
/// @param exit the exit button, or null for the default one
/// @param columns how many buttons sit side by side
/// @param closable whether Escape closes it
record DialogView(@NotNull Component title, @NotNull List<BodyCell> body, @NotNull List<InputView> inputs,
        @NotNull List<ButtonView> actions, ButtonCell.@Nullable Shown exit, int columns, boolean closable) {

    DialogView {
        Objects.requireNonNull(title, "title");
        body = List.copyOf(body);
        inputs = List.copyOf(inputs);
        actions = List.copyOf(actions);
    }

    /// This view with `shown` as its fields, like after the player entered them.
    @NotNull DialogView withInputs(@NotNull List<InputView> shown) {
        return new DialogView(title, body, shown, actions, exit, columns, closable);
    }

    /// One field and the value it shows.
    ///
    /// @param index its position among the dialog's fields, which names it in responses
    /// @param shown the value as the game shows it: clamped text, a choice's position, a slider within its range
    record InputView(int index, @NotNull DialogInput<?> input, @NotNull Object shown) {

        InputView {
            Objects.requireNonNull(input, "input");
            Objects.requireNonNull(shown, "shown");
        }
    }

    /// One button of the grid.
    ///
    /// @param index its position among the buttons added, shown or not, which names it in clicks
    record ButtonView(int index, ButtonCell.@NotNull Shown cell) {

        ButtonView {
            Objects.requireNonNull(cell, "cell");
        }
    }
}
