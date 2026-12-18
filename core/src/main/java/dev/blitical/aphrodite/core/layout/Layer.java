package dev.blitical.aphrodite.core.layout;

import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.event.Propagation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A mounted rectangle of cells: an element, a pane or a whole canvas.
///
/// - Coordinates are **local** and always inside the rectangle its parent gave it.
/// - Owning thread only.
public interface Layer<C> {

    /// The cell at `x, y`. **Tracked:** reads only the signals needed to find the visible content.
    @NotNull C read(int x, int y);

    /// Offers the event to the handlers at `x, y`, topmost first. **Untracked.**
    @NotNull Propagation route(int x, int y, @NotNull Dispatch dispatch);

    /// The element layer whose content is visible at `x, y`, or `null` if everything there passes. **Untracked.**
    @Nullable Object ownerAt(int x, int y);
}
