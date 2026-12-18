package dev.blitical.aphrodite.layout.pane;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.jetbrains.annotations.NotNull;

/// A pane that shows **one element per list item**, in the order of its [Flow].
///
/// - Each item gets a **key**. While a key stays in the list, its element and state stay alive, even if it moves.
/// - Only cells whose item changed or moved are redrawn.
/// - An item removed from the list has its element closed.
/// - Items that don't fit aren't rendered. Use [Pages#split(Signal, Signal, int, Function, Function)] to page
///   through them.
/// - **Keys must be unique** within the list. A duplicate is reported and left out.
///
/// ```java
/// ListPane.ofItems(players, Player::getUniqueId, player -> Item.of(headOf(player)))
///         .flow(Flow.rows().gap(1));
/// ```
///
/// @param items the items to show
/// @param key gives each item its key
/// @param render creates an item's element once, from a signal holding that item's latest value
/// @param flow the order cells are filled in
public record ListPane<T, C>(@NotNull Signal<List<T>> items, @NotNull Function<? super T, ?> key,
        @NotNull Function<? super Signal<T>, ? extends Element<C>> render, @NotNull Flow flow) implements Pane<C> {

    public ListPane {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(render, "render");
        Objects.requireNonNull(flow, "flow");
    }

    /// A list pane whose elements are created from **the item they first showed**.
    ///
    /// An item replaced by a new value with the same key keeps its element, so that element still shows the old
    /// value. **Need the latest value?** Use [#ofLive(Signal, Function, Function)].
    public static <T, C> @NotNull ListPane<T, C> ofItems(@NotNull Signal<List<T>> items,
            @NotNull Function<? super T, ?> key, @NotNull Function<? super T, ? extends Element<C>> render) {
        Objects.requireNonNull(render, "render");
        return new ListPane<>(items, key, row -> render.apply(row.peek()), Flow.rows());
    }

    /// A list pane whose elements get **a signal of their item**, which updates when a new value with the same key
    /// arrives.
    public static <T, C> @NotNull ListPane<T, C> ofLive(@NotNull Signal<List<T>> items,
            @NotNull Function<? super T, ?> key, @NotNull Function<? super Signal<T>, ? extends Element<C>> render) {
        return new ListPane<>(items, key, render, Flow.rows());
    }

    public @NotNull ListPane<T, C> flow(@NotNull Flow order) {
        return new ListPane<>(items, key, render, order);
    }

    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        new ListRows<>(this, canvas).start();
    }
}
