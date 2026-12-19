package dev.blitical.aphrodite.layout.modifier;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The canvas a rotated or flipped pane draws on: **cells are moved, never their content**.
///
/// - Nested panes are transformed too, so a pane written without knowing about rotation still turns correctly.
/// - [dev.blitical.aphrodite.layout.CellHandler]s get cells in the pane's own coordinates.
final class TransformedCanvas<C> extends ForwardingCanvas<C> {

    private final @NotNull Transform transform;
    private final int width;
    private final int height;

    private TransformedCanvas(@NotNull Canvas<C> delegate, @NotNull Transform transform) {
        super(delegate);
        this.transform = transform;
        this.width = transform.turns() ? delegate.height() : delegate.width();
        this.height = transform.turns() ? delegate.width() : delegate.height();
    }

    static <C> @NotNull Pane<C> transform(@NotNull Pane<C> pane, @NotNull Transform transform) {
        Objects.requireNonNull(pane, "pane");
        return new TransformedPane<>(pane, transform);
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
        if (x < 0 || y < 0 || x >= width || y >= height) {
            throw new IllegalArgumentException(
                    "Cell " + x + ", " + y + " is outside this " + width + " by " + height + " canvas");
        }
        Position cell = transform.map(x, y, width, height);
        return new MappedHandle(delegate.set(cell.x(), cell.y(), element, z), 1, 1);
    }

    @Override
    public @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position, @NotNull Area area, int z) {
        Position corner = transform.mapCorner(position.x(), position.y(), area.width(), area.height(), width, height);
        Area drawn = transform.turns() ? area.turned() : area;
        LayerHandle handle = delegate.pane(transform(pane, transform), corner, drawn, z);
        return new MappedHandle(handle, area.width(), area.height());
    }

    /// Cells reach handlers **in the pane's own coordinates**.
    @Override
    public <E> void on(@NotNull Class<E> type, @NotNull ListenOptions options,
            @NotNull DeliveryHandler<? super E> handler) {
        Objects.requireNonNull(handler, "handler");
        delegate.on(type, options, (event, delivery) -> handler.handle(event, delivery.cell()
                .map(cell -> delivery.atCell(transform.unmap(cell.x(), cell.y(), width, height)))
                .orElse(delivery)));
    }

    private record TransformedPane<C>(@NotNull Pane<C> pane, @NotNull Transform transform) implements Pane<C> {

        @Override
        public void mount(@NotNull Canvas<C> canvas) {
            pane.mount(new TransformedCanvas<>(canvas, transform));
        }

        @Override
        public @Nullable Area size() {
            Area size = pane.size();
            return size != null && transform.turns() ? size.turned() : size;
        }
    }

    /// Moves a layer by **its corner in pane coordinates**, translated to the canvas.
    private final class MappedHandle implements LayerHandle {

        private final @NotNull LayerHandle handle;
        private final int rectWidth;
        private final int rectHeight;

        private MappedHandle(@NotNull LayerHandle handle, int rectWidth, int rectHeight) {
            this.handle = handle;
            this.rectWidth = rectWidth;
            this.rectHeight = rectHeight;
        }

        @Override
        public void moveTo(int x, int y) {
            handle.moveTo(transform.mapCorner(x, y, rectWidth, rectHeight, width, height));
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
}
