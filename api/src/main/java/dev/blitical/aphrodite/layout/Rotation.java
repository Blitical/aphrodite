package dev.blitical.aphrodite.layout;

/// How far [Pane#rotate(Rotation)] turns a pane, clockwise.
///
/// Turning by 90 or 270 degrees **swaps the pane's width and height**, so a 3 by 1 pane needs a 1 by 3 area.
public enum Rotation {
    CLOCKWISE_90,
    CLOCKWISE_180,
    CLOCKWISE_270
}
