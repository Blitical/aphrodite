package dev.blitical.aphrodite.layout.pane;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// A pane that fills **a share of its cells** with one element and the rest with another.
///
/// - `progress` goes from `0.0` (nothing filled) to `1.0` (everything filled). Values outside are clamped.
/// - Cells fill in the order of its [Flow], left to right by default.
/// - **Only cells that cross the line redraw** when progress changes.
///
/// ```java
/// ui.pane(ProgressBar.of(health, Item.of(redGlass), Item.of(grayGlass)), Position.of(0, 0), Area.of(9, 1));
/// ```
///
/// @param progress how much is filled, from `0.0` to `1.0`
/// @param filled the element in filled cells
/// @param empty the element in the other cells
/// @param flow the order cells fill in
public record ProgressBar<C>(@NotNull Signal<Double> progress, @NotNull Element<C> filled, @NotNull Element<C> empty,
        @NotNull Flow flow) implements Pane<C> {

    public ProgressBar {
        Objects.requireNonNull(progress, "progress");
        Objects.requireNonNull(filled, "filled");
        Objects.requireNonNull(empty, "empty");
        Objects.requireNonNull(flow, "flow");
    }

    public static <C> @NotNull ProgressBar<C> of(@NotNull Signal<Double> progress, @NotNull Element<C> filled,
            @NotNull Element<C> empty) {
        return new ProgressBar<>(progress, filled, empty, Flow.rows());
    }

    public @NotNull ProgressBar<C> flow(@NotNull Flow order) {
        return new ProgressBar<>(progress, filled, empty, order);
    }

    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        List<Position> cells = flow.layout(canvas.area(), flow.capacity(canvas.area()));
        int total = cells.size();
        Signal<Integer> filledCells = canvas.computed(
                () -> (int) Math.round(Math.clamp(progress.get(), 0.0, 1.0) * total));

        for (int index = 0; index < total; index++) {
            Position cell = cells.get(index);
            int threshold = index;
            canvas.set(cell.x(), cell.y(), empty, 0);
            canvas.set(cell.x(), cell.y(), filled, 1)
                    .visibleWhen(canvas.computed(() -> filledCells.get() > threshold));
        }
    }
}
