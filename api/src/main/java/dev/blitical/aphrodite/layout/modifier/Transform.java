package dev.blitical.aphrodite.layout.modifier;

import dev.blitical.aphrodite.layout.Flip;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.Rotation;
import org.jetbrains.annotations.NotNull;

/// Maps cells between a pane's own coordinates and the coordinates of the canvas it is drawn on.
///
/// `width` and `height` are always the pane's **own** size, before the transform.
enum Transform {
    CLOCKWISE_90 {
        @Override
        int x(int x, int y, int width, int height) {
            return height - 1 - y;
        }

        @Override
        int y(int x, int y, int width, int height) {
            return x;
        }

        @Override
        @NotNull Position unmap(int x, int y, int width, int height) {
            return Position.of(y, height - 1 - x);
        }
    },
    CLOCKWISE_180 {
        @Override
        int x(int x, int y, int width, int height) {
            return width - 1 - x;
        }

        @Override
        int y(int x, int y, int width, int height) {
            return height - 1 - y;
        }

        @Override
        @NotNull Position unmap(int x, int y, int width, int height) {
            return map(x, y, width, height);
        }
    },
    CLOCKWISE_270 {
        @Override
        int x(int x, int y, int width, int height) {
            return y;
        }

        @Override
        int y(int x, int y, int width, int height) {
            return width - 1 - x;
        }

        @Override
        @NotNull Position unmap(int x, int y, int width, int height) {
            return Position.of(width - 1 - y, x);
        }
    },
    MIRROR_HORIZONTAL {
        @Override
        int x(int x, int y, int width, int height) {
            return width - 1 - x;
        }

        @Override
        int y(int x, int y, int width, int height) {
            return y;
        }

        @Override
        @NotNull Position unmap(int x, int y, int width, int height) {
            return map(x, y, width, height);
        }
    },
    MIRROR_VERTICAL {
        @Override
        int x(int x, int y, int width, int height) {
            return x;
        }

        @Override
        int y(int x, int y, int width, int height) {
            return height - 1 - y;
        }

        @Override
        @NotNull Position unmap(int x, int y, int width, int height) {
            return map(x, y, width, height);
        }
    };

    static @NotNull Transform of(@NotNull Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90 -> CLOCKWISE_90;
            case CLOCKWISE_180 -> CLOCKWISE_180;
            case CLOCKWISE_270 -> CLOCKWISE_270;
        };
    }

    static @NotNull Transform of(@NotNull Flip flip) {
        return switch (flip) {
            case HORIZONTAL -> MIRROR_HORIZONTAL;
            case VERTICAL -> MIRROR_VERTICAL;
        };
    }

    abstract int x(int x, int y, int width, int height);

    abstract int y(int x, int y, int width, int height);

    /// The pane cell drawn at canvas cell `x, y`.
    abstract @NotNull Position unmap(int x, int y, int width, int height);

    /// Whether the pane is drawn **with width and height swapped**.
    boolean turns() {
        return this == CLOCKWISE_90 || this == CLOCKWISE_270;
    }

    /// The canvas cell where pane cell `x, y` is drawn.
    @NotNull Position map(int x, int y, int width, int height) {
        return Position.of(x(x, y, width, height), y(x, y, width, height));
    }

    /// The canvas position of the top-left corner of a `rectWidth` by `rectHeight` rectangle at pane cell `x, y`.
    @NotNull Position mapCorner(int x, int y, int rectWidth, int rectHeight, int width, int height) {
        int farX = x + rectWidth - 1;
        int farY = y + rectHeight - 1;
        int left = Math.min(x(x, y, width, height), x(farX, farY, width, height));
        int top = Math.min(y(x, y, width, height), y(farX, farY, width, height));
        return Position.of(left, top);
    }
}
