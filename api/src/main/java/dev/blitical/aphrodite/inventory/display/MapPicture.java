package dev.blitical.aphrodite.inventory.display;

import java.util.Arrays;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A **128 × 128 picture** for a map, as map colour ids, row by row.
///
/// - Turn an image into colour ids with Bukkit's `MapPalette.imageToBytes`, after scaling it to 128 × 128.
/// - It keeps its own copy, and hands out copies.
public final class MapPicture {

    /// The width and height of every map picture.
    public static final int SIZE = 128;

    private final byte @NotNull [] colors;

    private MapPicture(byte @NotNull [] colors) {
        this.colors = colors;
    }

    /// A picture of these colour ids, row by row.
    ///
    /// @throws IllegalArgumentException if there aren't exactly 128 × 128 of them
    public static @NotNull MapPicture of(byte @NotNull [] colors) {
        if (colors.length != SIZE * SIZE) {
            throw new IllegalArgumentException("A map picture has " + SIZE * SIZE + " pixels, got " + colors.length);
        }
        return new MapPicture(colors.clone());
    }

    /// A picture of one colour id.
    public static @NotNull MapPicture filled(byte color) {
        byte[] colors = new byte[SIZE * SIZE];
        Arrays.fill(colors, color);
        return new MapPicture(colors);
    }

    /// A copy of the colour ids, row by row.
    public byte @NotNull [] colors() {
        return colors.clone();
    }

    /// The colour id at `x`, `y`, counted from the top-left.
    ///
    /// @throws IndexOutOfBoundsException if that is outside the picture
    public byte color(int x, int y) {
        return colors[Objects.checkIndex(y, SIZE) * SIZE + Objects.checkIndex(x, SIZE)];
    }

    /// This picture with `color` at `x`, `y`.
    ///
    /// @throws IndexOutOfBoundsException if that is outside the picture
    public @NotNull MapPicture with(int x, int y, byte color) {
        byte[] changed = colors.clone();
        changed[Objects.checkIndex(y, SIZE) * SIZE + Objects.checkIndex(x, SIZE)] = color;
        return new MapPicture(changed);
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof MapPicture picture && Arrays.equals(colors, picture.colors);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(colors);
    }
}
