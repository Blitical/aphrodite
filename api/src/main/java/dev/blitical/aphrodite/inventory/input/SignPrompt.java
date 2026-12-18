package dev.blitical.aphrodite.inventory.input;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.jetbrains.annotations.NotNull;

/// What a [TextInput#sign(SignPrompt)] editor **starts with**.
///
/// ```java
/// SignPrompt.of("", "^^^^^^^^", "Enter an amount", "");
/// ```
///
/// @param lines        the four lines the sign starts with. The player can change all of them.
/// @param sign         the sign type, like [Material#OAK_SIGN]
/// @param timeoutTicks how long to wait for the player to finish before cancelling
public record SignPrompt(@NotNull List<Component> lines, @NotNull Material sign, long timeoutTicks) {

    private static final int LINES = 4;
    private static final long DEFAULT_TIMEOUT_TICKS = 20 * 60 * 2;

    /// @throws IllegalArgumentException if there aren't four lines, `sign` isn't a standing sign, or `timeoutTicks`
    ///         is less than 1
    public SignPrompt {
        lines = List.copyOf(lines);
        Objects.requireNonNull(sign, "sign");
        if (lines.size() != LINES) {
            throw new IllegalArgumentException("A sign has " + LINES + " lines, got " + lines.size());
        }
        if (!Tag.STANDING_SIGNS.isTagged(sign)) {
            throw new IllegalArgumentException(sign + " isn't a standing sign");
        }
        if (timeoutTicks < 1) {
            throw new IllegalArgumentException("timeoutTicks must be at least 1, got " + timeoutTicks);
        }
    }

    /// A prompt waiting two minutes.
    ///
    /// @throws IllegalArgumentException if there aren't four lines or `sign` isn't a standing sign
    public SignPrompt(@NotNull List<Component> lines, @NotNull Material sign) {
        this(lines, sign, DEFAULT_TIMEOUT_TICKS);
    }

    /// An oak sign starting with these four lines, waiting two minutes.
    ///
    /// @throws IllegalArgumentException if there aren't four lines
    public static @NotNull SignPrompt of(@NotNull String @NotNull ... lines) {
        return new SignPrompt(Arrays.stream(lines).map(Component::text).map(Component.class::cast).toList(),
                Material.OAK_SIGN, DEFAULT_TIMEOUT_TICKS);
    }

    /// An oak sign starting with these four lines.
    ///
    /// @throws IllegalArgumentException if there aren't four lines
    public static @NotNull SignPrompt of(@NotNull List<Component> lines) {
        return new SignPrompt(lines, Material.OAK_SIGN, DEFAULT_TIMEOUT_TICKS);
    }

    /// This prompt on another sign type, like [Material#CHERRY_SIGN].
    ///
    /// @throws IllegalArgumentException if `type` isn't a standing sign
    public @NotNull SignPrompt sign(@NotNull Material type) {
        return new SignPrompt(lines, type, timeoutTicks);
    }

    /// This prompt, waiting `ticks` ticks for the player to finish. Two minutes by default.
    ///
    /// @throws IllegalArgumentException if `ticks` is less than 1
    public @NotNull SignPrompt timeout(long ticks) {
        return new SignPrompt(lines, sign, ticks);
    }
}
