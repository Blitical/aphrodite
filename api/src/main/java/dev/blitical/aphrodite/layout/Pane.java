package dev.blitical.aphrodite.layout;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.Modifier;
import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.layout.modifier.PaneModifiers;
import dev.blitical.aphrodite.layout.reveal.Reveal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A **group of elements** filling a rectangle of cells.
///
/// - [#mount(Canvas)] runs **each time the pane is placed**, with a [Canvas] exactly the size of its rectangle.
///   Place elements and other panes on it, create state, subscribe to events.
/// - A pane is only a description, so **one pane can be placed many times** and shown to many viewers.
/// - The parent decides where it goes and how big it is, with [Canvas#pane(Pane, Position, Area)].
/// - `C` is the cell type, like [dev.blitical.aphrodite.inventory.ItemCell].
///
/// **Any lambda is a pane**, which is how you write your own:
///
/// ```java
/// Pane<ItemCell> toolbar = bar -> {
///     bar.set(0, 0, previousArrow);
///     bar.set(bar.width() - 1, 0, nextArrow);
/// };
///
/// ui.pane(toolbar.fill(Item.of(glass)), Position.of(0, 5), Area.of(9, 1));
/// ```
///
/// Ready-made panes live in [dev.blitical.aphrodite.layout.pane].
@FunctionalInterface
public interface Pane<C> {

    /// Fills `canvas`, which is the size of the rectangle this pane was given.
    void mount(@NotNull Canvas<C> canvas);

    /// The size this pane **always has**, or `null` if it fits whatever area it is given.
    ///
    /// Panes with a size can be placed without an [Area], using [Canvas#pane(Pane, Position)].
    default @Nullable Area size() {
        return null;
    }

    /// A pane with nothing in it.
    static <C> @NotNull Pane<C> empty() {
        return canvas -> {
        };
    }

    /// A pane showing `element` **in every cell**. Each cell gets its own copy of the element.
    static <C> @NotNull Pane<C> filled(@NotNull Element<C> element) {
        return Pane.<C>empty().fill(element);
    }

    /// This pane wrapped in `modifier`.
    ///
    /// **The last modifier you add is the outermost one**, just like with elements.
    default @NotNull Pane<C> with(@NotNull PaneModifier<C> modifier) {
        Objects.requireNonNull(modifier, "modifier");
        return Objects.requireNonNull(modifier.modify(this), "The pane modifier returned null");
    }

    /// Shows `element` in every cell **below** this pane's content, so it only shows where the content passes.
    default @NotNull Pane<C> fill(@NotNull Element<C> element) {
        return with(PaneModifiers.fill(element));
    }

    /// Shows `element` in every cell along the edge, **on top of** this pane's content.
    ///
    /// Pair it with [#inset(int)] to keep the content clear of the border.
    default @NotNull Pane<C> border(@NotNull Element<C> element) {
        return with(PaneModifiers.border(element));
    }

    /// Turns this pane clockwise. Turning by 90 or 270 degrees **swaps its width and height**.
    default @NotNull Pane<C> rotate(@NotNull Rotation rotation) {
        return with(PaneModifiers.rotate(rotation));
    }

    default @NotNull Pane<C> flip(@NotNull Flip flip) {
        return with(PaneModifiers.flip(flip));
    }

    /// Hides the cells `mask` marks with `0`. **Hidden cells pass**, so whatever is below this pane shows there, and
    /// they don't receive events.
    default @NotNull Pane<C> mask(@NotNull Mask mask) {
        return with(PaneModifiers.mask(mask));
    }

    /// Like [#mask(Mask)], written as rows of `1` and `0`.
    ///
    /// @throws IllegalArgumentException if a row holds anything other than `0` and `1`
    default @NotNull Pane<C> mask(@NotNull String @NotNull ... rows) {
        return mask(Mask.of(rows));
    }

    /// Leaves `cells` empty cells on every side. The pane's own size grows by `2 * cells` each way.
    ///
    /// @throws IllegalArgumentException if `cells` is negative
    default @NotNull Pane<C> inset(int cells) {
        return with(PaneModifiers.inset(cells));
    }

    /// Repeats this pane in tiles of `tile` size across the whole area. Tiles that don't fit are cut off.
    default @NotNull Pane<C> tile(@NotNull Area tile) {
        return with(PaneModifiers.tile(tile));
    }

    /// Shifts this pane's content by `offset`, **following the signal**. Content shifted outside is cut off.
    default @NotNull Pane<C> offset(@NotNull Signal<Position> offset) {
        return with(PaneModifiers.offset(offset));
    }

    /// Applies an **element** modifier to every element in this pane, including those in nested panes.
    ///
    /// ```java
    /// shopPane.each(Item.debounce(10));
    /// ```
    default @NotNull Pane<C> each(@NotNull Modifier<C> modifier) {
        return with(PaneModifiers.each(modifier));
    }

    /// Uncovers this pane **one wave of cells at a time** each time it is placed, as `reveal` describes.
    default @NotNull Pane<C> reveal(@NotNull Reveal<C> reveal) {
        return with(PaneModifiers.reveal(reveal));
    }

    /// Subscribes `handler` to events of `type` for the whole pane.
    ///
    /// Targeted events reach it **after every element in the pane** passed on them.
    default <E> @NotNull Pane<C> on(@NotNull Class<E> type,
            @NotNull EventHandler<? super E> handler) {
        return with(PaneModifiers.on(type, handler));
    }

    /// Like [#on(Class, EventHandler)], for events aimed at a cell, and **tells `handler` which cell was hit**.
    ///
    /// ```java
    /// grid.onCell(InventoryClick.class, (click, cell) -> {
    ///     selected.set(cell);
    ///     return Propagation.CONSUME;
    /// });
    /// ```
    default <E> @NotNull Pane<C> onCell(@NotNull Class<E> type,
            @NotNull CellHandler<? super E> handler) {
        return with(PaneModifiers.onCell(type, handler));
    }
}
