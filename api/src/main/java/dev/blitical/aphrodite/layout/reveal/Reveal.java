package dev.blitical.aphrodite.layout.reveal;

import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// How a pane **uncovers its cells one wave at a time** when it appears. Apply it with
/// [dev.blitical.aphrodite.layout.Pane#reveal(Reveal)].
///
/// - It starts again **each time the pane is placed**, so every page of a list animates in.
/// - Covered cells pass, so the layers below show through, unless a [#placeholder(Object)] is set.
/// - Covered cells **don't hear events** aimed at them.
/// - [#guard(Class)] makes covered cells **swallow** events of one type, instead of letting them reach the layers
///   below. [#blocking()] swallows them everywhere in the pane until the last wave shows.
///
/// ```java
/// ui.pane(shop.reveal(Item.reveal(2).order(RevealOrder.columns()).blocking()), Position.ORIGIN, Area.of(9, 5));
/// ```
///
/// @param ticksPerWave    how long each wave waits before showing
/// @param order           which cells show in which wave
/// @param placeholder     what covered cells show, or `null` to let the layers below show through
/// @param guarded         the event type covered cells swallow, or `null` for none
/// @param blocksUntilDone whether every cell swallows `guarded` events until the last wave shows
public record Reveal<C>(long ticksPerWave, @NotNull RevealOrder order, @Nullable C placeholder,
        @Nullable Class<?> guarded, boolean blocksUntilDone) {

    /// @throws IllegalArgumentException if `ticksPerWave` is less than 1
    /// @throws IllegalStateException if `blocksUntilDone` is set without a guarded event type
    public Reveal {
        Objects.requireNonNull(order, "order");
        if (ticksPerWave < 1) {
            throw new IllegalArgumentException("ticksPerWave must be at least 1, got " + ticksPerWave);
        }
        if (blocksUntilDone && guarded == null) {
            throw new IllegalStateException("A blocking reveal needs an event type to block, see guard(Class)");
        }
    }

    /// Shows one cell every `ticks` ticks, reading order, with nothing over the covered cells.
    ///
    /// @throws IllegalArgumentException if `ticks` is less than 1
    public static <C> @NotNull Reveal<C> every(long ticks) {
        return new Reveal<>(ticks, RevealOrder.cells(), null, null, false);
    }

    /// This reveal, uncovering cells in `cellOrder`.
    public @NotNull Reveal<C> order(@NotNull RevealOrder cellOrder) {
        return new Reveal<>(ticksPerWave, cellOrder, placeholder, guarded, blocksUntilDone);
    }

    /// This reveal, showing `covered` over cells that haven't shown yet.
    public @NotNull Reveal<C> placeholder(@NotNull C covered) {
        return new Reveal<>(ticksPerWave, order, Objects.requireNonNull(covered, "covered"), guarded,
                blocksUntilDone);
    }

    /// This reveal, with covered cells **swallowing events of `type`**, so a placeholder can't be clicked through.
    public @NotNull Reveal<C> guard(@NotNull Class<?> type) {
        return new Reveal<>(ticksPerWave, order, placeholder, Objects.requireNonNull(type, "type"),
                blocksUntilDone);
    }

    /// This reveal, with **every cell** swallowing the guarded events until the last wave shows.
    ///
    /// @throws IllegalStateException if no event type is guarded yet
    public @NotNull Reveal<C> blocking() {
        return new Reveal<>(ticksPerWave, order, placeholder, guarded, true);
    }
}
