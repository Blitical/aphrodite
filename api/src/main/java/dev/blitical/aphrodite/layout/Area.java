package dev.blitical.aphrodite.layout;

import org.jetbrains.annotations.NotNull;

/// The **size** of a pane: how many cells wide and high it is.
///
/// Where the pane goes is a separate [Position].
public record Area(int width, int height) {

    /// @throws IllegalArgumentException if `width` or `height` is less than 1, or the area holds more cells than an
    ///         `int` can count
    public Area {
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("An area needs at least 1 by 1 cells, got " + width + " by " + height);
        }
        if ((long) width * height > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("An area of " + width + " by " + height + " cells is too large");
        }
    }

    /// @throws IllegalArgumentException if `width` or `height` is less than 1, or the area is too large
    public static @NotNull Area of(int width, int height) {
        return new Area(width, height);
    }

    /// How many cells this area holds.
    public int cells() {
        return width * height;
    }

    public boolean contains(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    /// This area with width and height swapped, as it looks after turning 90 degrees.
    public @NotNull Area turned() {
        return new Area(height, width);
    }
}
