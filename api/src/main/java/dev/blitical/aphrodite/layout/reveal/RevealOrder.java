package dev.blitical.aphrodite.layout.reveal;

import dev.blitical.aphrodite.layout.Area;
import org.jetbrains.annotations.NotNull;

/// The order a [Reveal] uncovers cells in.
///
/// - Every cell gets a **wave number**. Wave `0` shows first, then wave `1`, and so on.
/// - Cells sharing a wave **show together**, so [#rows()] uncovers a whole row at a time.
/// - Write your own as a lambda. Wave numbers can't be negative.
///
/// ```java
/// RevealOrder outsideIn = (x, y, area) -> Math.min(Math.min(x, y),
///         Math.min(area.width() - 1 - x, area.height() - 1 - y));
/// ```
@FunctionalInterface
public interface RevealOrder {

    /// The wave the cell at `x, y` shows in, inside a pane of `area` size.
    int wave(int x, int y, @NotNull Area area);

    /// One cell at a time, **left to right, then top to bottom**, like reading.
    static @NotNull RevealOrder cells() {
        return (x, y, area) -> y * area.width() + x;
    }

    /// One cell at a time, **top to bottom, then left to right**.
    static @NotNull RevealOrder cellsByColumn() {
        return (x, y, area) -> x * area.height() + y;
    }

    /// **A whole row** at a time, from the top.
    static @NotNull RevealOrder rows() {
        return (x, y, area) -> y;
    }

    /// **A whole column** at a time, from the left.
    static @NotNull RevealOrder columns() {
        return (x, y, area) -> x;
    }

    /// Diagonal stripes, **from the top-left corner** to the bottom-right one.
    static @NotNull RevealOrder diagonal() {
        return (x, y, area) -> x + y;
    }

    /// Growing rings, **from the centre out**.
    static @NotNull RevealOrder fromCenter() {
        return (x, y, area) -> Math.max(Math.abs(2 * x - area.width() + 1), Math.abs(2 * y - area.height() + 1)) / 2;
    }
}
