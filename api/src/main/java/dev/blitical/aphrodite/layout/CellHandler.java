package dev.blitical.aphrodite.layout;

import dev.blitical.aphrodite.event.Propagation;
import org.jetbrains.annotations.NotNull;

/// Handles a targeted event **and learns which cell it hit**.
///
/// - `cell` is in the coordinates of the pane or canvas that subscribed, so `0, 0` is its own top-left corner.
/// - Subscribe with [Canvas#onCell(Class, CellHandler)] or [Pane#onCell(Class, CellHandler)].
@FunctionalInterface
public interface CellHandler<E> {

    @NotNull Propagation handle(@NotNull E event, @NotNull Position cell);
}
