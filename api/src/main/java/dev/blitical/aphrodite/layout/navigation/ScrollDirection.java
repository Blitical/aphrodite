package dev.blitical.aphrodite.layout.navigation;

import dev.blitical.aphrodite.layout.Position;
import org.jetbrains.annotations.NotNull;

/// A way to scroll, as seen by the player: [#DOWN] shows **content further down**.
public enum ScrollDirection {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    private final @NotNull Position step;

    ScrollDirection(int x, int y) {
        this.step = Position.of(x, y);
    }

    /// One cell in this direction.
    public @NotNull Position step() {
        return step;
    }
}
