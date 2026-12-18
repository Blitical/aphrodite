package dev.blitical.aphrodite.inventory;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.pane.Flow;
import dev.blitical.aphrodite.layout.pane.ProgressBar;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// A [ProgressBar] the viewer **sets by clicking**: `level` is how many cells are filled.
///
/// - Clicking a cell fills everything up to and including it.
/// - **Clicking the last filled cell empties it**, so the level can go back to 0.
/// - `level` goes from 0 to the number of cells. Values outside show as empty or full.
/// - **`filled` and `empty` are only for looks.** The slider handles the click after them, so one that consumes
///   clicks stops the slider from moving.
///
/// ```java
/// MutableSignal<Integer> volume = ui.signal(3);
/// ui.pane(Slider.of(volume, Item.of(greenGlass), Item.of(grayGlass)), Position.of(0, 2), Area.of(9, 1));
/// ```
///
/// @param level how many cells are filled
/// @param filled the element in filled cells
/// @param empty the element in the other cells
/// @param flow the order cells fill in
public record Slider(@NotNull MutableSignal<Integer> level, @NotNull Element<ItemCell> filled,
        @NotNull Element<ItemCell> empty, @NotNull Flow flow) implements Pane<ItemCell> {

    public Slider {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(filled, "filled");
        Objects.requireNonNull(empty, "empty");
        Objects.requireNonNull(flow, "flow");
    }

    public static @NotNull Slider of(@NotNull MutableSignal<Integer> level, @NotNull Element<ItemCell> filled,
            @NotNull Element<ItemCell> empty) {
        return new Slider(level, filled, empty, Flow.rows());
    }

    public @NotNull Slider flow(@NotNull Flow order) {
        return new Slider(level, filled, empty, order);
    }

    @Override
    public void mount(@NotNull Canvas<ItemCell> canvas) {
        List<Position> cells = flow.layout(canvas.area(), flow.capacity(canvas.area()));
        double total = cells.size();
        Signal<Double> progress = canvas.computed(() -> level.get() / total);
        new ProgressBar<>(progress, filled, empty, flow).mount(canvas);

        canvas.onCell(InventoryClick.class, (click, cell) -> {
            int index = cells.indexOf(cell);
            if (index < 0) {
                return Propagation.PASS;
            }
            level.update(current -> current == index + 1 ? index : index + 1);
            return Propagation.CONSUME;
        });
    }
}
