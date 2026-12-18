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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The canvas a [RegionPane]'s content draws on: **one row, whose cells are scattered** over the canvas below.
///
/// - Row cell `x` is `cells[x]` of the canvas below. Everything else, like a row below the region, is off-screen.
/// - Nested panes keep their own size and coordinates; only the cells that land on the row show.
/// - **Layers move in row coordinates.** An element moved off the row is hidden until it moves back.
/// - [dev.blitical.aphrodite.layout.CellHandler]s get cells in the coordinates of whoever subscribed.
final class RegionCanvas<C> extends ForwardingCanvas<C> {

    private final @NotNull Region region;
    private final @NotNull List<Movable> placed = new ArrayList<>();
    private final int width;
    private final int height;
    private int originX;
    private int originY;

    private RegionCanvas(@NotNull Canvas<C> delegate, @NotNull Region region, int originX, int originY, int width,
            int height) {
        super(delegate);
        this.region = region;
        this.originX = originX;
        this.originY = originY;
        this.width = width;
        this.height = height;
    }

    /// A canvas drawing a row into `cells` of `delegate`, in order.
    static <C> @NotNull RegionCanvas<C> of(@NotNull Canvas<C> delegate, @NotNull List<Position> cells) {
        return new RegionCanvas<>(delegate, new Region(cells), 0, 0, cells.size(), 1);
    }

    @Override
    public int width() {
        return width;
    }

    @Override
    public int height() {
        return height;
    }

    @Override
    public @NotNull LayerHandle set(int x, int y, @NotNull Element<C> element, int z) {
        Objects.requireNonNull(element, "element");
        if (x < 0 || y < 0 || x >= width || y >= height) {
            throw new IllegalArgumentException("Cell " + x + ", " + y + " is outside this " + width + " by " + height
                    + " canvas");
        }
        Position cell = region.cellAt(originX + x, originY + y);
        Position at = cell == null ? region.anyCell() : cell;
        ElementHandle handle = new ElementHandle(delegate.set(at.x(), at.y(), element, z), x, y);
        handle.apply();
        placed.add(handle);
        return handle;
    }

    @Override
    public @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position, @NotNull Area area, int z) {
        Objects.requireNonNull(pane, "pane");
        PaneHandle handle = new PaneHandle(position.x(), position.y());
        LayerHandle layer = delegate.pane(view -> {
            RegionCanvas<C> nested = new RegionCanvas<>(view, region, originX + position.x(), originY + position.y(),
                    area.width(), area.height());
            handle.nested = nested;
            pane.mount(nested);
        }, Position.ORIGIN, delegate.area(), z);
        handle.layer = layer;
        placed.add(handle);
        return handle;
    }

    /// Events aimed at a cell outside this canvas pass by. Events for the whole screen reach `handler` as they are.
    @Override
    public <E> void on(@NotNull Class<E> type, @NotNull ListenOptions options,
            @NotNull DeliveryHandler<? super E> handler) {
        Objects.requireNonNull(handler, "handler");
        delegate.on(type, options, (event, delivery) -> {
            Position hit = delivery.cell().orElse(null);
            if (hit == null) {
                return handler.handle(event, delivery);
            }
            Integer row = region.rowOf(hit);
            if (row == null) {
                return Propagation.PASS;
            }
            int x = row - originX;
            int y = -originY;
            return x >= 0 && y >= 0 && x < width && y < height
                    ? handler.handle(event, delivery.atCell(Position.of(x, y)))
                    : Propagation.PASS;
        });
    }

    /// Moves this canvas, and everything on it, so its corner sits at row cell `x, y`.
    private void moveOrigin(int x, int y) {
        originX = x;
        originY = y;
        for (Movable layer : placed) {
            layer.apply();
        }
    }

    /// The row's cells, and back.
    private static final class Region {

        private final @NotNull Position @NotNull [] cells;
        private final @NotNull Map<Position, Integer> rows;

        private Region(@NotNull List<Position> cells) {
            this.cells = cells.toArray(Position[]::new);
            this.rows = new HashMap<>(this.cells.length * 2);
            for (int row = 0; row < this.cells.length; row++) {
                rows.putIfAbsent(this.cells[row], row);
            }
        }

        private @Nullable Position cellAt(int x, int y) {
            return y == 0 && x >= 0 && x < cells.length ? cells[x] : null;
        }

        private @NotNull Position anyCell() {
            return cells[0];
        }

        private @Nullable Integer rowOf(@NotNull Position cell) {
            return rows.get(cell);
        }
    }

    private interface Movable {

        /// Puts the layer where its row position says, after it or the canvas moved.
        void apply();
    }

    /// An element, placed on its row cell, or hidden while that cell is off the row.
    private final class ElementHandle implements LayerHandle, Movable {

        private final @NotNull LayerHandle handle;
        private int x;
        private int y;
        private @NotNull Signal<Boolean> visible = Signal.constant(true);
        private boolean onRow = true;

        private ElementHandle(@NotNull LayerHandle handle, int x, int y) {
            this.handle = handle;
            this.x = x;
            this.y = y;
        }

        @Override
        public void apply() {
            Position cell = region.cellAt(originX + x, originY + y);
            if (cell != null) {
                handle.moveTo(cell.x(), cell.y());
            }
            boolean nowOnRow = cell != null;
            if (nowOnRow != onRow || !nowOnRow) {
                onRow = nowOnRow;
                handle.visibleWhen(nowOnRow ? visible : Signal.constant(false));
            }
        }

        @Override
        public void moveTo(int x, int y) {
            this.x = x;
            this.y = y;
            apply();
        }

        @Override
        public void z(int z) {
            handle.z(z);
        }

        @Override
        public void visible(boolean shown) {
            visibleWhen(Signal.constant(shown));
        }

        @Override
        public void visibleWhen(@NotNull Signal<Boolean> shown) {
            visible = Objects.requireNonNull(shown, "shown");
            if (onRow) {
                handle.visibleWhen(shown);
            }
        }

        @Override
        public void remove() {
            placed.remove(this);
            handle.remove();
        }
    }

    /// A nested pane, moved by moving its own canvas.
    private final class PaneHandle implements LayerHandle, Movable {

        private @Nullable LayerHandle layer;
        private @Nullable RegionCanvas<C> nested;
        private int x;
        private int y;

        private PaneHandle(int x, int y) {
            this.x = x;
            this.y = y;
        }

        @Override
        public void apply() {
            RegionCanvas<C> canvas = nested;
            if (canvas != null) {
                canvas.moveOrigin(originX + x, originY + y);
            }
        }

        @Override
        public void moveTo(int x, int y) {
            this.x = x;
            this.y = y;
            apply();
        }

        @Override
        public void z(int z) {
            Objects.requireNonNull(layer).z(z);
        }

        @Override
        public void visible(boolean shown) {
            Objects.requireNonNull(layer).visible(shown);
        }

        @Override
        public void visibleWhen(@NotNull Signal<Boolean> shown) {
            Objects.requireNonNull(layer).visibleWhen(shown);
        }

        @Override
        public void remove() {
            placed.remove(this);
            Objects.requireNonNull(layer).remove();
        }
    }
}
