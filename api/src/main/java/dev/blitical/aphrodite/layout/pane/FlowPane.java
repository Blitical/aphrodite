package dev.blitical.aphrodite.layout.pane;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// A pane that lays a **fixed list of elements** out one after another, following a [Flow].
///
/// - For a list that changes, use [ListPane] instead.
/// - Elements that don't fit aren't rendered.
///
/// ```java
/// FlowPane.of(swordIcon, bowIcon, axeIcon)
///         .flow(Flow.rows().gap(1).align(Flow.Alignment.CENTER));
/// ```
///
/// @param elements the elements, in order
/// @param flow the order cells are filled in
/// @param repeating whether the elements **repeat until every cell is filled**
public record FlowPane<C>(@NotNull List<Element<C>> elements, @NotNull Flow flow, boolean repeating)
        implements Pane<C> {

    public FlowPane {
        elements = List.copyOf(elements);
        Objects.requireNonNull(flow, "flow");
    }

    @SafeVarargs
    public static <C> @NotNull FlowPane<C> of(@NotNull Element<C> @NotNull ... elements) {
        return new FlowPane<>(Arrays.asList(elements), Flow.rows(), false);
    }

    public static <C> @NotNull FlowPane<C> of(@NotNull List<? extends Element<C>> elements) {
        return new FlowPane<>(List.copyOf(elements), Flow.rows(), false);
    }

    public @NotNull FlowPane<C> flow(@NotNull Flow order) {
        return new FlowPane<>(elements, order, repeating);
    }

    /// This pane, repeating its elements until every cell is filled.
    public @NotNull FlowPane<C> repeat() {
        return new FlowPane<>(elements, flow, true);
    }

    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        if (elements.isEmpty()) {
            return;
        }
        int count = repeating ? flow.capacity(canvas.area()) : elements.size();
        List<Position> cells = flow.layout(canvas.area(), count);
        for (int index = 0; index < cells.size(); index++) {
            Position cell = cells.get(index);
            canvas.set(cell.x(), cell.y(), elements.get(index % elements.size()));
        }
    }
}
