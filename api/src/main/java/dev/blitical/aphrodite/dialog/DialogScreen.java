package dev.blitical.aphrodite.dialog;

import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.Screen;
import dev.blitical.aphrodite.flow.ScreenOptions;
import java.util.Objects;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// A reusable screen shown as **one of the game's dialogs**: text, items, fields and buttons over the world.
///
/// - **The game can't change part of an open dialog**, so it is shown again, whole, whenever what it shows changes,
///   at most once per batch of changes.
/// - Showing it again **wipes what the player typed** since they last clicked a button, because the game only sends
///   fields with a click. Dialogs with fields that change on their own can [refresh only after a
///   click](Builder#refreshOnlyAfterClicks()) instead.
/// - It closes when the player clicks the exit button or presses Escape, dies, changes world or leaves, when
///   something else opens over it, or with [DialogCanvas#close()].
/// - It stacks with inventory screens: either can push the other, see [dev.blitical.aphrodite.flow.ScreenNavigator].
/// - **The game never says when another plugin shows its own dialog over it, or clears it.** Aphrodite still counts
///   it as open then, and shows it again on its next change. Close it with [Dialogs#close(Player)] before showing
///   one of your own.
///
/// ```java
/// DialogScreen notice = DialogScreen.of(Component.text("Welcome"), ui -> {
///     ui.body(Component.text("Thanks for joining!"));
///     ui.exit(Button.of(Component.text("Let's go")));
/// });
/// notice.open(player);
/// ```
///
/// @param title shown above the dialog, unless the setup makes it follow a signal
/// @param setup fills the dialog, once per viewer
/// @param options how it behaves around closing and pausing; [ScreenOptions#strictLock()] doesn't apply
/// @param refreshesOnChange whether it is shown again as soon as what it shows changes, or only after a click
public record DialogScreen(@NotNull Component title, @NotNull Consumer<? super DialogCanvas> setup,
        @NotNull ScreenOptions options, boolean refreshesOnChange) implements Screen {

    public DialogScreen {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(setup, "setup");
        Objects.requireNonNull(options, "options");
    }

    public static @NotNull DialogScreen of(@NotNull Component title, @NotNull Consumer<? super DialogCanvas> setup) {
        return new DialogScreen(title, setup, ScreenOptions.DEFAULT, true);
    }

    public static @NotNull Builder builder(@NotNull Component title) {
        return new Builder(title);
    }

    /// @throws IllegalStateException if Aphrodite isn't running
    @Override
    public void open(@NotNull Player viewer) {
        AphroditeProvider.get().dialogs().open(this, viewer);
    }

    public static final class Builder {

        private final @NotNull Component title;
        private @NotNull Consumer<? super DialogCanvas> setup = ui -> {
        };
        private @NotNull ScreenOptions options = ScreenOptions.DEFAULT;
        private boolean refreshesOnChange = true;

        private Builder(@NotNull Component title) {
            this.title = Objects.requireNonNull(title, "title");
        }

        public @NotNull Builder setup(@NotNull Consumer<? super DialogCanvas> setup) {
            this.setup = Objects.requireNonNull(setup, "setup");
            return this;
        }

        /// Holds the dialog's effects back while another screen is pushed over it.
        public @NotNull Builder freezeWhilePaused() {
            options = options.freezeWhilePaused();
            return this;
        }

        /// Whether the player can close it at first. See
        /// [DialogCanvas#closable(dev.blitical.aphrodite.reactive.Signal)].
        public @NotNull Builder closable(boolean playerCanClose) {
            options = options.closable(playerCanClose);
            return this;
        }

        /// Shows the dialog again **only after the player clicks a button**, never while they type. The game shows a
        /// "waiting for response" screen between the click and the new dialog.
        public @NotNull Builder refreshOnlyAfterClicks() {
            refreshesOnChange = false;
            return this;
        }

        public @NotNull DialogScreen build() {
            return new DialogScreen(title, setup, options, refreshesOnChange);
        }
    }
}
