package dev.blitical.aphrodite.layout;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A pattern of **shown and hidden cells**, written as rows of `1` and `0`.
///
/// - `1` shows a cell, `0` hides it.
/// - Cells outside the pattern are **shown**, so a short pattern only affects the top-left corner.
/// - Used by [Pane#mask(Mask)] to hide cells, and by [dev.blitical.aphrodite.layout.pane.Flow#skip(Mask)] to leave
///   cells out of a layout.
///
/// ```java
/// Mask corners = Mask.of(
///         "011111110",
///         "111111111",
///         "011111110");
/// ```
public final class Mask {

    private final @NotNull List<String> rows;
    private final boolean @NotNull [][] shown;

    private Mask(@NotNull List<String> rows) {
        this.rows = List.copyOf(rows);
        this.shown = new boolean[this.rows.size()][];
        for (int y = 0; y < shown.length; y++) {
            String row = this.rows.get(y);
            shown[y] = new boolean[row.length()];
            for (int x = 0; x < row.length(); x++) {
                char cell = row.charAt(x);
                if (cell != '0' && cell != '1') {
                    throw new IllegalArgumentException("A mask only holds 0 and 1, got '" + cell + "' in \"" + row
                            + "\"");
                }
                shown[y][x] = cell == '1';
            }
        }
    }

    /// @throws IllegalArgumentException if a row holds anything other than `0` and `1`
    public static @NotNull Mask of(@NotNull String @NotNull ... rows) {
        Objects.requireNonNull(rows, "rows");
        return new Mask(Arrays.asList(rows));
    }

    public boolean shows(int x, int y) {
        if (y < 0 || y >= shown.length) {
            return true;
        }
        boolean[] row = shown[y];
        return x < 0 || x >= row.length || row[x];
    }

    public boolean hides(int x, int y) {
        return !shows(x, y);
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof Mask mask && rows.equals(mask.rows);
    }

    @Override
    public int hashCode() {
        return rows.hashCode();
    }

    @Override
    public @NotNull String toString() {
        return "Mask" + rows;
    }
}
