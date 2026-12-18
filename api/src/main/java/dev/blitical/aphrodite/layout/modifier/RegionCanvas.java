package dev.blitical.aphrodite.layout.modifier;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The canvas a [RegionPane]'s content draws on: **one row, whose cells are scattered** over the canvas below.
///
/// - Cell `x, 0` of this row is `cells[x]` of the canvas below. A `null` cell is a hole that shows nothing.
/// - Nested panes get the cells their rectangle covers, so a list pane flows through the region in order.
/// - [dev.blitical.aphrodite.layout.CellHandler]s get cells as row positions.
/// - **Layers inside a region can't move**, because a region has no shape to move them in.
final class RegionCanvas<C> extends ForwardingCanvas<C> {

    private final @Nullable Position @NotNull [] cells;
    private final @NotNull Map<Position, Integer> rowOf;

    RegionCanvas(@NotNull Canvas<C> delegate, @Nullable Position @NotNull [] cells) {
        super(delegate);
        this.cells = cells;
        this.rowOf = new HashMap<>(cells.length * 2);
        for (int x = 0; x < cells.length; x++) {
            Position cell = cells[x];
            if (cell != null) {
                rowOf.putIfAbsent(cell, x);
            }
        }
    }

    @Override
    public int width() {
        return cells.length;
    }

    @Override
    public int height() {
        return 1;
    }

    @Override
    public @NotNull LayerHandle set(int x, int y, @NotNull Element<C> element, int z) {
        Objects.requireNonNull(element, "element");
        if (x < 0 || y != 0 || x >= cells.length) {
            throw new IllegalArgumentException("Cell " + x + ", " + y + " is outside this region of " + cells.length
                    + " cells");
        }
        Position cell = cells[x];
        return cell == null ? NoLayer.INSTANCE : new FixedHandle(delegate.set(cell.x(), cell.y(), element, z));
    }

    @Override
    public @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position, @NotNull Area area, int z) {
        Objects.requireNonNull(pane, "pane");
        @Nullable Position[] covered = new Position[area.width()];
        if (position.y() <= 0 && position.y() + area.height() > 0) {
            for (int x = 0; x < covered.length; x++) {
                int row = position.x() + x;
                covered[x] = row >= 0 && row < cells.length ? cells[row] : null;
            }
        }
        LayerHandle placed = delegate.pane(view -> pane.mount(new RegionCanvas<>(view, covered)), Position.ORIGIN,
                delegate.area(), z);
        return new FixedHandle(placed);
    }

    /// Events aimed at a cell outside the region pass by. Events for the whole screen reach `handler` as they are.
    @Override
    public <E> void on(@NotNull Class<E> type, @NotNull ListenOptions options,
            @NotNull DeliveryHandler<? super E> handler) {
        Objects.requireNonNull(handler, "handler");
        delegate.on(type, options, (event, delivery) -> {
            Position hit = delivery.cell().orElse(null);
            if (hit == null) {
                return handler.handle(event, delivery);
            }
            Integer row = rowOf.get(hit);
            return row == null ? Propagation.PASS : handler.handle(event, delivery.atCell(Position.of(row, 0)));
        });
    }

    /// A placed layer that can change everything but its place.
    private record FixedHandle(@NotNull LayerHandle handle) implements LayerHandle {

        @Override
        public void moveTo(int x, int y) {
            throw new UnsupportedOperationException("Layers inside a pattern region can't move");
        }

        @Override
        public void z(int z) {
            handle.z(z);
        }

        @Override
        public void visible(boolean visible) {
            handle.visible(visible);
        }

        @Override
        public void visibleWhen(@NotNull Signal<Boolean> visible) {
            handle.visibleWhen(visible);
        }

        @Override
        public void remove() {
            handle.remove();
        }
    }

    /// The handle of an element placed on a hole: there is nothing to change.
    private enum NoLayer implements LayerHandle {
        INSTANCE;

        @Override
        public void moveTo(int x, int y) {
        }

        @Override
        public void z(int z) {
        }

        @Override
        public void visible(boolean visible) {
        }

        @Override
        public void visibleWhen(@NotNull Signal<Boolean> visible) {
        }

        @Override
        public void remove() {
        }
    }
}
