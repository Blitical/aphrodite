package dev.blitical.aphrodite.layout.pane;

import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Mask;
import dev.blitical.aphrodite.layout.Position;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// The order panes like [ListPane] and [FlowPane] **fill their cells in**.
///
/// - **Lines** are rows ([#rows()]) or columns ([#columns()]). A line fills up before the next one starts.
/// - **Gap** leaves empty cells between items in a line.
/// - **Alignment** decides where a line that isn't full puts its items.
/// - **Skip** leaves out the cells a [Mask] marks with `0`, and the next item takes the next free cell.
///
/// ```java
/// Flow centered = Flow.rows().gap(1).align(Flow.Alignment.CENTER);
/// ```
public record Flow(@NotNull Orientation orientation, int gap, @NotNull Alignment alignment, @NotNull Mask skip) {

    private static final @NotNull Mask NOTHING_SKIPPED = Mask.of();

    /// @throws IllegalArgumentException if `gap` is negative
    public Flow {
        Objects.requireNonNull(orientation, "orientation");
        Objects.requireNonNull(alignment, "alignment");
        Objects.requireNonNull(skip, "skip");
        if (gap < 0) {
            throw new IllegalArgumentException("gap can't be negative, got " + gap);
        }
    }

    /// Left to right, then the next row down. **The default.**
    public static @NotNull Flow rows() {
        return new Flow(Orientation.ROWS, 0, Alignment.START, NOTHING_SKIPPED);
    }

    /// Top to bottom, then the next column to the right.
    public static @NotNull Flow columns() {
        return new Flow(Orientation.COLUMNS, 0, Alignment.START, NOTHING_SKIPPED);
    }

    /// @throws IllegalArgumentException if `cells` is negative
    public @NotNull Flow gap(int cells) {
        return new Flow(orientation, cells, alignment, skip);
    }

    public @NotNull Flow align(@NotNull Alignment alignment) {
        return new Flow(orientation, gap, alignment, skip);
    }

    public @NotNull Flow skip(@NotNull Mask skipped) {
        return new Flow(orientation, gap, alignment, skipped);
    }

    /// How many items fit in `area`.
    public int capacity(@NotNull Area area) {
        int capacity = 0;
        for (List<Position> line : lines(area)) {
            capacity += slots(line.size());
        }
        return capacity;
    }

    /// The cells of the first `count` items in `area`, in order. Items that don't fit are left out.
    ///
    /// Alignment moves **the items themselves**, gaps included, so an end-aligned line ends in its last free cell.
    public @NotNull List<Position> layout(@NotNull Area area, int count) {
        List<Position> cells = new ArrayList<>(Math.max(0, Math.min(count, area.cells())));
        int stride = gap + 1;
        int remaining = count;
        for (List<Position> line : lines(area)) {
            if (remaining <= 0) {
                break;
            }
            int taken = Math.min(remaining, slots(line.size()));
            if (taken == 0) {
                continue;
            }
            int span = (taken - 1) * stride + 1;
            int start = switch (alignment) {
                case START -> 0;
                case CENTER -> (line.size() - span) / 2;
                case END -> line.size() - span;
            };
            for (int item = 0; item < taken; item++) {
                cells.add(line.get(start + item * stride));
            }
            remaining -= taken;
        }
        return cells;
    }

    private int slots(int freeCells) {
        return (int) (((long) freeCells + gap) / ((long) gap + 1));
    }

    /// The free cells of each line, in order.
    private @NotNull List<List<Position>> lines(@NotNull Area area) {
        boolean byRows = orientation == Orientation.ROWS;
        int lineCount = byRows ? area.height() : area.width();
        int lineLength = byRows ? area.width() : area.height();

        List<List<Position>> lines = new ArrayList<>(lineCount);
        for (int line = 0; line < lineCount; line++) {
            List<Position> free = new ArrayList<>(lineLength);
            for (int step = 0; step < lineLength; step++) {
                int x = byRows ? step : line;
                int y = byRows ? line : step;
                if (skip.shows(x, y)) {
                    free.add(Position.of(x, y));
                }
            }
            lines.add(free);
        }
        return lines;
    }

    public enum Orientation {
        ROWS,
        COLUMNS
    }

    public enum Alignment {
        START,
        CENTER,
        END
    }
}
