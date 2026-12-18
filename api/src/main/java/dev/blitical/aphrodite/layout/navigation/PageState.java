package dev.blitical.aphrodite.layout.navigation;

import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Collection;
import java.util.Objects;
import java.util.function.IntUnaryOperator;
import org.jetbrains.annotations.NotNull;

/// **Which page is shown**, shared by the pages and the buttons that turn them.
///
/// - [#current()] is always a real page: when the list shrinks, it **moves back to the last page** by itself.
/// - [#count()] follows the items and the page size. A [dev.blitical.aphrodite.layout.navigation.PagedList] sets the page
///   size to the slots it has, so there is nothing to keep in sync.
/// - Create it in the screen setup, so it **survives page switches**. Owning thread only.
///
/// ```java
/// PageState pages = PageState.of(ui, products);
/// ui.pane(PagedList.of(pages, products, Product::id, ProductIcons::of), Position.of(1, 1), Area.of(7, 3));
/// ui.slot(45, NavButtons.previous(pages, arrowLeft));
/// ui.slot(53, NavButtons.next(pages, arrowRight));
/// ```
public final class PageState {

    private final @NotNull MutableSignal<Integer> wanted;
    private final @NotNull MutableSignal<Integer> pageSize;
    private final @NotNull Signal<Integer> count;
    private final @NotNull Signal<Integer> current;
    private final @NotNull Signal<Boolean> hasNext;
    private final @NotNull Signal<Boolean> hasPrevious;
    private final @NotNull MutableSignal<Boolean> wrapping;

    private PageState(@NotNull Scope scope, @NotNull IntUnaryOperator pagesForSize, int initialPageSize) {
        this.wanted = scope.signal(0);
        this.pageSize = scope.signal(initialPageSize);
        this.wrapping = scope.signal(false);
        this.count = scope.computed(() -> Math.max(1, pagesForSize.applyAsInt(pageSize.get())));
        this.current = scope.computed(() -> Math.clamp(wanted.get(), 0, count.get() - 1));
        this.hasNext = scope.computed(() -> canWrap() || current.get() < count.get() - 1);
        this.hasPrevious = scope.computed(() -> canWrap() || current.get() > 0);
    }

    /// Pages through `items`. The page size comes from the [dev.blitical.aphrodite.layout.navigation.PagedList] showing
    /// them.
    public static @NotNull PageState of(@NotNull Scope scope, @NotNull Signal<? extends Collection<?>> items) {
        Objects.requireNonNull(items, "items");
        return new PageState(scope, size -> Math.ceilDiv(items.get().size(), size), 1);
    }

    /// Pages through `items`, `perPage` at a time, for pages you lay out yourself.
    ///
    /// @throws IllegalArgumentException if `perPage` is less than 1
    public static @NotNull PageState of(@NotNull Scope scope, @NotNull Signal<? extends Collection<?>> items,
            int perPage) {
        Objects.requireNonNull(items, "items");
        return new PageState(scope, size -> Math.ceilDiv(items.get().size(), size), requirePositive(perPage));
    }

    /// A fixed number of pages, like the pages of [dev.blitical.aphrodite.layout.pane.Pages#of(Signal)].
    public static @NotNull PageState fixed(@NotNull Scope scope, @NotNull Signal<Integer> pageCount) {
        Objects.requireNonNull(pageCount, "pageCount");
        return new PageState(scope, size -> pageCount.get(), 1);
    }

    /// Makes the last page's "next" go to the first page, and the first page's "previous" to the last.
    public @NotNull PageState wrapAround(boolean wrap) {
        wrapping.set(wrap);
        return this;
    }

    /// The page shown, from 0.
    public @NotNull Signal<Integer> current() {
        return current;
    }

    /// How many pages there are. **Never less than 1**, so an empty list still has one empty page.
    public @NotNull Signal<Integer> count() {
        return count;
    }

    public @NotNull Signal<Boolean> hasNext() {
        return hasNext;
    }

    public @NotNull Signal<Boolean> hasPrevious() {
        return hasPrevious;
    }

    /// How many items fit on one page.
    public @NotNull Signal<Integer> pageSize() {
        return pageSize;
    }

    /// Sets how many items fit on one page. Panes like [dev.blitical.aphrodite.layout.navigation.PagedList] call it.
    ///
    /// @throws IllegalArgumentException if `size` is less than 1
    public void pageSize(int size) {
        pageSize.set(requirePositive(size));
    }

    public void next() {
        int shown = current.peek();
        int pages = count.peek();
        go(shown + 1 < pages ? shown + 1 : wrapping.peek() ? 0 : shown);
    }

    public void previous() {
        int shown = current.peek();
        go(shown > 0 ? shown - 1 : wrapping.peek() ? count.peek() - 1 : shown);
    }

    public void first() {
        go(0);
    }

    public void last() {
        go(count.peek() - 1);
    }

    /// Shows page `page`, kept between the first and last page.
    public void go(int page) {
        wanted.set(Math.clamp(page, 0, count.peek() - 1));
    }

    private boolean canWrap() {
        return wrapping.get() && count.get() > 1;
    }

    private static int requirePositive(int perPage) {
        if (perPage < 1) {
            throw new IllegalArgumentException("A page holds at least 1 item, got " + perPage);
        }
        return perPage;
    }
}
