package dev.blitical.aphrodite.layout.navigation;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.pane.Flow;
import dev.blitical.aphrodite.layout.pane.ListPane;
import dev.blitical.aphrodite.layout.pane.SwitchPane;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.jetbrains.annotations.NotNull;

/// A list split into pages, **as many items per page as fit** where it is placed.
///
/// - The page shown, and the page count, live in a [PageState], so buttons can turn the pages.
/// - Placed on a pattern region, a page holds exactly as many items as the region has cells.
/// - Each page works like a [ListPane]: items keep their element while their key stays on the page.
///
/// ```java
/// PageState pages = PageState.of(ui, products);
/// ui.pane(PagedList.of(pages, products, Product::id, ProductIcons::of), Position.of(1, 1), Area.of(7, 3));
/// ```
///
/// @param pages which page shows, and how many there are
/// @param items everything to page through
/// @param key gives each item its key
/// @param render creates an item's element
/// @param flow the order a page fills its cells in
public record PagedList<T, C>(@NotNull PageState pages, @NotNull Signal<List<T>> items,
        @NotNull Function<? super T, ?> key, @NotNull Function<? super T, ? extends Element<C>> render,
        @NotNull Flow flow) implements Pane<C> {

    public PagedList {
        Objects.requireNonNull(pages, "pages");
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(render, "render");
        Objects.requireNonNull(flow, "flow");
    }

    public static <T, C> @NotNull PagedList<T, C> of(@NotNull PageState pages, @NotNull Signal<List<T>> items,
            @NotNull Function<? super T, ?> key, @NotNull Function<? super T, ? extends Element<C>> render) {
        return new PagedList<>(pages, items, key, render, Flow.rows());
    }

    public @NotNull PagedList<T, C> flow(@NotNull Flow order) {
        return new PagedList<>(pages, items, key, render, order);
    }

    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        int capacity = flow.capacity(canvas.area());
        Object binder = new Object();
        pages.bind(binder, capacity);
        canvas.onCleanup(() -> pages.unbind(binder));
        if (capacity < 1) {
            return;
        }
        int perPage = capacity;
        SwitchPane.<Integer, C>of(pages.current(), (page, context) -> {
            Signal<List<T>> slice = context.computed(() -> slice(items.get(), page, perPage));
            return ListPane.<T, C>ofItems(slice, key, render).flow(flow);
        }).mount(canvas);
    }

    private static <T> @NotNull List<T> slice(@NotNull List<T> items, int page, int perPage) {
        int from = (int) Math.min(items.size(), (long) page * perPage);
        return List.copyOf(items.subList(from, Math.min(items.size(), from + perPage)));
    }
}
