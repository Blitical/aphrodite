package dev.blitical.aphrodite.layout;

import org.jetbrains.annotations.NotNull;

/// A cell position: `x` counts columns from the left, `y` counts rows from the top, both **starting at 0**.
///
/// When placing a pane it is the pane's **top-left corner**, in the coordinates of the canvas it is placed on.
/// Negative values are allowed there: the part of the pane outside the canvas is cut off.
public record Position(int x, int y) {

    public static final @NotNull Position ORIGIN = new Position(0, 0);

    public static @NotNull Position of(int x, int y) {
        return x == 0 && y == 0 ? ORIGIN : new Position(x, y);
    }

    public @NotNull Position plus(@NotNull Position other) {
        return of(x + other.x, y + other.y);
    }

    public @NotNull Position minus(@NotNull Position other) {
        return of(x - other.x, y - other.y);
    }
}
