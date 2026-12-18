package dev.blitical.aphrodite.layout;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.Propagation;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// A grid of cells you **fill with elements and panes**, stacked by `z`.
///
/// How a cell is drawn:
///
/// - Layers are checked from the **highest `z` down**. Equal `z`? The layer placed later is on top.
/// - The first layer that draws something there wins. A layer that draws [#pass()] lets the one below show through.
/// - **Hidden layers cost nothing:** a layer fully covered by another isn't even subscribed to.
///
/// More facts:
///
/// - Coordinates start at `0, 0` in the top-left corner.
/// - A canvas is also a [RenderContext], so state created here lives as long as the canvas.
/// - Handlers subscribed on the canvas itself sit **below every layer**: they see targeted events no layer consumed.
/// - **Owning thread only**, like [RenderContext#on(Class, dev.blitical.aphrodite.event.EventHandler)].
/// - **Placed from inside an effect?** The layer belongs to that effect's current run, and is removed before the
///   effect runs again. Use [#untracked(Runnable)] to keep it.
public interface Canvas<C> extends RenderContext {

    int width();

    int height();

    default @NotNull Area area() {
        return Area.of(width(), height());
    }

    /// The cell value that draws nothing, so **the layer below shows through**.
    @NotNull C pass();

    /// Places `element` at `x, y` with `z` 0.
    ///
    /// @throws IllegalArgumentException if `x, y` is outside this canvas
    /// @throws IllegalStateException if called from another thread
    default @NotNull LayerHandle set(int x, int y, @NotNull Element<C> element) {
        return set(x, y, element, 0);
    }

    /// Places `element` at `x, y` on layer `z`.
    ///
    /// @throws IllegalArgumentException if `x, y` is outside this canvas
    /// @throws IllegalStateException if called from another thread
    @NotNull LayerHandle set(int x, int y, @NotNull Element<C> element, int z);

    /// Places `pane` over **this whole canvas** with `z` 0.
    ///
    /// @throws IllegalStateException if called from another thread
    default @NotNull LayerHandle pane(@NotNull Pane<C> pane) {
        return pane(pane, Position.ORIGIN, area(), 0);
    }

    /// Places `pane` at `position` with **its own [Pane#size()]** and `z` 0.
    ///
    /// @throws IllegalArgumentException if `pane` has no size of its own
    /// @throws IllegalStateException if called from another thread
    default @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position) {
        return pane(pane, position, 0);
    }

    /// Places `pane` at `position` with **its own [Pane#size()]** on layer `z`.
    ///
    /// @throws IllegalArgumentException if `pane` has no size of its own
    /// @throws IllegalStateException if called from another thread
    default @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position, int z) {
        Area size = pane.size();
        if (size == null) {
            throw new IllegalArgumentException("This pane has no size of its own, so it needs an Area");
        }
        return pane(pane, position, size, z);
    }

    /// Places `pane` with its top-left corner at `position`, `area` cells big, with `z` 0.
    ///
    /// @throws IllegalStateException if called from another thread
    default @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position, @NotNull Area area) {
        return pane(pane, position, area, 0);
    }

    /// Places `pane` with its top-left corner at `position`, `area` cells big, on layer `z`.
    ///
    /// Parts of the pane outside this canvas are cut off.
    ///
    /// @throws IllegalStateException if called from another thread
    @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position, @NotNull Area area, int z);

    /// Subscribes `handler` to events of `type` aimed at a cell that no layer consumed, and **tells it which cell was
    /// hit**. Events for the whole screen don't reach it.
    ///
    /// @throws IllegalStateException if called from another thread
    default <E> void onCell(@NotNull Class<E> type, @NotNull CellHandler<? super E> handler) {
        Objects.requireNonNull(handler, "handler");
        on(type, ListenOptions.DEFAULT, (event, delivery) -> delivery.cell()
                .map(cell -> handler.handle(event, cell))
                .orElse(Propagation.PASS));
    }
}
