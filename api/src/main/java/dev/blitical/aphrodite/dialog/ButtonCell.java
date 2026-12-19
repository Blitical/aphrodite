package dev.blitical.aphrodite.dialog;

import java.util.Objects;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// What one element draws into **one button of a dialog**.
///
/// - [#pass()]: draws nothing, so the button is **left out** of the dialog.
/// - [#of(Component)]: a button with a label.
///
/// Clicks are handled with events and modifiers, like [Button#onClick(java.util.function.Consumer)].
public sealed interface ButtonCell permits ButtonCell.Pass, ButtonCell.Shown {

    /// The width of a button, in pixels, unless you give one.
    int DEFAULT_WIDTH = 150;

    static @NotNull ButtonCell pass() {
        return Pass.INSTANCE;
    }

    static @NotNull Shown of(@NotNull Component label) {
        return new Shown(label, null, DEFAULT_WIDTH);
    }

    record Pass() implements ButtonCell {

        private static final @NotNull Pass INSTANCE = new Pass();
    }

    /// @param tooltip what hovering it shows, or null
    /// @param width from 1 to 1024 pixels
    record Shown(@NotNull Component label, @Nullable Component tooltip, int width) implements ButtonCell {

        public Shown {
            Objects.requireNonNull(label, "label");
            if (width < 1 || width > 1024) {
                throw new IllegalArgumentException("A button's width goes from 1 to 1024, got " + width);
            }
        }

        public @NotNull Shown withTooltip(@Nullable Component shown) {
            return new Shown(label, shown, width);
        }

        public @NotNull Shown withWidth(int pixels) {
            return new Shown(label, tooltip, pixels);
        }
    }
}
