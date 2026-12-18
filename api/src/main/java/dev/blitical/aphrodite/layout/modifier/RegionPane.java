package dev.blitical.aphrodite.layout.modifier;

import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// Draws `content` into **any cells you pick**, in order, as if they were one long row.
///
/// - The cells don't have to touch: a frame, a cross, or the slots around a centre item all work.
/// - Content like a [dev.blitical.aphrodite.layout.pane.ListPane] fills them in the order given, and a
///   [dev.blitical.aphrodite.layout.navigation.PagedList] puts exactly as many items on a page as there are cells.
/// - Cells outside the canvas are left out.
/// - [dev.blitical.aphrodite.layout.pane.PatternPane#region(char, Pane)] builds one from a pattern.
///
/// @param cells where the row's cells are, in the canvas this pane is placed on
/// @param content what to draw in them
public record RegionPane<C>(@NotNull List<Position> cells, @NotNull Pane<C> content) implements Pane<C> {

    public RegionPane {
        cells = List.copyOf(cells);
        Objects.requireNonNull(content, "content");
    }

    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        Position[] inside = cells.stream()
                .filter(cell -> canvas.area().contains(cell.x(), cell.y()))
                .toArray(Position[]::new);
        if (inside.length > 0) {
            content.mount(new RegionCanvas<>(canvas, inside));
        }
    }
}
