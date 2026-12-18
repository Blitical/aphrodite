package dev.blitical.aphrodite.inventory;

/// Which part of the open view a click landed in.
public enum ClickArea {
    /// The screen itself, the top inventory.
    TOP,
    /// The viewer's own inventory, below the screen.
    PLAYER,
    /// Outside the window, or on its border.
    OUTSIDE
}
