package dev.blitical.aphrodite.core.inventory.menu;

/// Turns a `0.0` to `1.0` progress into the whole steps a window's progress bar counts in.
final class Progress {

    private Progress() {
    }

    /// `fraction` of `steps`, rounded, clamped to `0..steps`. NaN counts as 0.
    static int steps(double fraction, int steps) {
        if (!(fraction > 0)) {
            return 0;
        }
        return (int) Math.round(Math.min(fraction, 1.0) * steps);
    }
}
