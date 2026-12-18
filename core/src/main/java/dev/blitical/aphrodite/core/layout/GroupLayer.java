package dev.blitical.aphrodite.core.layout;

import dev.blitical.aphrodite.core.event.HandlerChain;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Child layers stacked by `z`, composited **per cell**.
///
/// How a cell is read:
///
/// - Each cell has its own coverage: the children covering it from the top down (highest `z` first, later insertion
///   first on equal `z`), with their offsets.
/// - [#read(int, int)] walks that list and **stops at the first visible child that doesn't pass**. Children below it
///   are never read, so they are never subscribed.
/// - A layout change rebuilds the coverage once, but **a cell only re-reads when its own coverage changed**, so
///   moving one row of a list only redraws the cells that row left and entered.
public final class GroupLayer<C> implements Layer<C> {

    private static final @NotNull Cover<?> @NotNull [] NOTHING = new Cover<?>[0];
    private static final @NotNull Comparator<Placement<?>> TOP_FIRST = Comparator
            .comparingInt((Placement<?> placement) -> placement.z)
            .thenComparingInt(placement -> placement.order)
            .reversed();

    private final @NotNull Scope scope;
    private final int width;
    private final int height;
    private final @NotNull Transparency<C> transparency;
    private final @Nullable HandlerChain handlers;
    private final @NotNull List<Placement<C>> children = new ArrayList<>();
    private final @NotNull MutableSignal<Integer> layoutVersion;
    private final @NotNull List<Signal<Cover<C>[]>> cells;
    private @Nullable Position routedCell;
    private int nextOrder;

    public GroupLayer(@NotNull Scope scope, int width, int height, @NotNull Transparency<C> transparency,
            @Nullable HandlerChain handlers) {
        this.scope = Objects.requireNonNull(scope, "scope");
        this.transparency = Objects.requireNonNull(transparency, "transparency");
        this.width = width;
        this.height = height;
        this.handlers = handlers;
        this.layoutVersion = scope.signal(0);

        Signal<Cover<C>[][]> coverage = scope.computed(this::buildCoverage, (previous, next) -> previous == next);
        this.cells = new ArrayList<>(width * height);
        for (int cell = 0; cell < width * height; cell++) {
            int index = cell;
            cells.add(scope.computed(() -> coverage.get()[index], Arrays::equals));
        }
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /// Adds `layer` on top of the children with the same `z`.
    ///
    /// It is **removed when `layerScope` closes**.
    public @NotNull Placement<C> add(@NotNull Layer<C> layer, @NotNull Scope layerScope, int x, int y, int width,
            int height, int z) {
        Placement<C> placement = new Placement<>(this, layer, layerScope, x, y, width, height, z, nextOrder++);
        children.add(placement);
        layoutChanged();
        layerScope.onCleanup(() -> remove(placement));
        return placement;
    }

    /// The cell currently being offered to this group's own handlers, or `null` outside routing. **Owning thread.**
    public @Nullable Position routedCell() {
        return routedCell;
    }

    @Override
    public @NotNull C read(int x, int y) {
        for (Cover<C> cover : cells.get(y * width + x).get()) {
            if (!cover.visible.get()) {
                continue;
            }
            C cell = cover.layer.read(x - cover.x, y - cover.y);
            if (!transparency.isPass(cell)) {
                return cell;
            }
        }
        return transparency.pass();
    }

    @Override
    public @NotNull Propagation route(int x, int y, @NotNull Object event) {
        for (Cover<C> cover : cells.get(y * width + x).peek()) {
            if (cover.visible.peek() && cover.layer.route(x - cover.x, y - cover.y, event) == Propagation.CONSUME) {
                return Propagation.CONSUME;
            }
        }
        if (handlers == null) {
            return Propagation.PASS;
        }

        Position previous = routedCell;
        routedCell = Position.of(x, y);
        try {
            return handlers.dispatch(event);
        } finally {
            routedCell = previous;
        }
    }

    @Override
    public @Nullable Object ownerAt(int x, int y) {
        for (Cover<C> cover : cells.get(y * width + x).peek()) {
            Object owner = cover.visible.peek() ? cover.layer.ownerAt(x - cover.x, y - cover.y) : null;
            if (owner != null) {
                return owner;
            }
        }
        return null;
    }

    @NotNull Domain domain() {
        return scope.domain();
    }

    void layoutChanged() {
        layoutVersion.update(version -> version + 1);
    }

    void remove(@NotNull Placement<C> placement) {
        if (children.remove(placement)) {
            placement.removed = true;
            layoutChanged();
        }
    }

    @SuppressWarnings("unchecked")
    private @NotNull Cover<C> @NotNull [][] buildCoverage() {
        layoutVersion.get();
        List<Placement<C>> ordered = new ArrayList<>(children);
        ordered.sort(TOP_FIRST);

        int[] counts = new int[width * height];
        for (Placement<C> child : ordered) {
            forEachCoveredCell(child, cell -> counts[cell]++);
        }

        Cover<C>[][] coverage = (Cover<C>[][]) new Cover<?>[counts.length][];
        for (int cell = 0; cell < counts.length; cell++) {
            coverage[cell] = counts[cell] == 0 ? (Cover<C>[]) NOTHING : (Cover<C>[]) new Cover<?>[counts[cell]];
            counts[cell] = 0;
        }
        for (Placement<C> child : ordered) {
            Cover<C> cover = new Cover<>(child.layer, child.x, child.y, child.visible);
            forEachCoveredCell(child, cell -> coverage[cell][counts[cell]++] = cover);
        }
        return coverage;
    }

    private void forEachCoveredCell(@NotNull Placement<C> child, @NotNull CellVisitor visitor) {
        int fromX = Math.max(0, child.x);
        int toX = Math.min(width, child.x + child.width);
        int fromY = Math.max(0, child.y);
        int toY = Math.min(height, child.y + child.height);
        for (int cellY = fromY; cellY < toY; cellY++) {
            for (int cellX = fromX; cellX < toX; cellX++) {
                visitor.visit(cellY * width + cellX);
            }
        }
    }

    @FunctionalInterface
    private interface CellVisitor {

        void visit(int cell);
    }

    /// One child as a cell sees it. **Compared by value**, so a cell whose children didn't change keeps quiet.
    private record Cover<C>(@NotNull Layer<C> layer, int x, int y, @NotNull Signal<Boolean> visible) {

        @Override
        public boolean equals(@Nullable Object other) {
            return other instanceof Cover<?> cover && layer == cover.layer && x == cover.x && y == cover.y
                    && visible == cover.visible;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(layer) * 31 + x * 17 + y;
        }
    }
}
