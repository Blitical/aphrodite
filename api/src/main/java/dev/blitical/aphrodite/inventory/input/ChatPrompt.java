package dev.blitical.aphrodite.inventory.input;

import java.util.Objects;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// What a [TextInput#chat(ChatPrompt)] question **says, and how long it waits**.
///
/// ```java
/// ChatPrompt.of(Component.text("Type a new name, or 'cancel'")).timeout(20 * 30);
/// ```
///
/// @param message      sent to the viewer when the question starts
/// @param timeoutTicks how long to wait for an answer before cancelling
/// @param cancelWord   an answer that cancels instead, ignoring case, or `null` for none
public record ChatPrompt(@NotNull Component message, long timeoutTicks, @Nullable String cancelWord) {

    private static final long DEFAULT_TIMEOUT_TICKS = 20 * 60;
    private static final @NotNull String DEFAULT_CANCEL_WORD = "cancel";

    /// @throws IllegalArgumentException if `timeoutTicks` is less than 1
    public ChatPrompt {
        Objects.requireNonNull(message, "message");
        if (timeoutTicks < 1) {
            throw new IllegalArgumentException("timeoutTicks must be at least 1, got " + timeoutTicks);
        }
    }

    /// Sends `message`, waits a minute, and cancels on `cancel`.
    public static @NotNull ChatPrompt of(@NotNull Component message) {
        return new ChatPrompt(message, DEFAULT_TIMEOUT_TICKS, DEFAULT_CANCEL_WORD);
    }

    /// This prompt, waiting `ticks` ticks for an answer.
    ///
    /// @throws IllegalArgumentException if `ticks` is less than 1
    public @NotNull ChatPrompt timeout(long ticks) {
        return new ChatPrompt(message, ticks, cancelWord);
    }

    /// This prompt, cancelling when the answer is `word`, ignoring case. `null` turns cancelling off.
    public @NotNull ChatPrompt cancelWord(@Nullable String word) {
        return new ChatPrompt(message, timeoutTicks, word);
    }
}
