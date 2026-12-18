package dev.blitical.aphrodite.layout.navigation;

import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Collection;
import java.util.Objects;
import java.util.function.IntUnaryOperator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// **Which page is shown**, shared by the pages and the buttons that turn them.
///
/// - [#current()] is always a real page: when the list shrinks, it **moves back to the last page**, and stays there.
/// - [#count()] follows the items and the page size. A [PagedList] sets the page size to the slots it has, so there is
///   nothing to keep in sync. **Until then, there is one page** and the buttons stay hidden.
/// - **One state pages one list.** Two lists of different sizes can't share it at the same time.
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
    private final @NotNull MutableSignal<Boolean> wrapping;
    private final @NotNull Signal<Integer> count;
    private final @NotNull Signal<Integer> current;
    private final @NotNull Signal<Boolean> hasNext;
    private final @NotNull Signal<Boolean> hasPrevious;
    private final @NotNull Signal<Boolean> hasLater;
    private final @NotNull Signal<Boolean> hasEarlier;
    private @Nullable Object binder;

    private PageState(@NotNull Scope scope, @NotNull IntUnaryOperator pagesForSize, int initialPageSize) {
        this.wanted = scope.signal(0);
        this.pageSize = scope.signal(initialPageSize);
        this.wrapping = scope.signal(false);
        this.count = scope.computed(() -> {
            int size = pageSize.get();
            return size < 1 ? 1 : Math.max(1, pagesForSize.applyAsInt(size));
        });
        this.current = scope.computed(() -> Math.clamp(wanted.get(), 0, count.get() - 1));
        this.hasLater = scope.computed(() -> current.get() < count.get() - 1);
        this.hasEarlier = scope.computed(() -> current.get() > 0);
        this.hasNext = scope.computed(() -> hasLater.get() || wrapping.get() && count.get() > 1);
        this.hasPrevious = scope.computed(() -> hasEarlier.get() || wrapping.get() && count.get() > 1);
        scope.effect(() -> {
            int last = count.get() - 1;
            if (wanted.peek() > last) {
                wanted.set(last);
            }
        });
    }

    /// Pages through `items`. The page size comes from the [PagedList] showing them.
    public static @NotNull PageState of(@NotNull Scope scope, @NotNull Signal<? extends Collection<?>> items) {
        Objects.requireNonNull(items, "items");
        return new PageState(scope, size -> Math.ceilDiv(items.get().size(), size), 0);
    }

    /// Pages through `items`, `perPage` at a time, for pages you lay out yourself.
    ///
    /// @throws IllegalArgumentException if `perPage` is less than 1
    public static @NotNull PageState of(@NotNull Scope scope, @NotNull Signal<? extends Collection<?>> items,
            int perPage) {
        Objects.requireNonNull(items, "items");
        if (perPage < 1) {
            throw new IllegalArgumentException("A page holds at least 1 item, got " + perPage);
        }
        return new PageState(scope, size -> Math.ceilDiv(items.get().size(), size), perPage);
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

    /// Whether [#next()] would change the page, wrapping included.
    public @NotNull Signal<Boolean> hasNext() {
        return hasNext;
    }

    /// Whether [#previous()] would change the page, wrapping included.
    public @NotNull Signal<Boolean> hasPrevious() {
        return hasPrevious;
    }

    /// Whether a page comes after the current one, **ignoring wrapping**.
    public @NotNull Signal<Boolean> hasLater() {
        return hasLater;
    }

    /// Whether a page comes before the current one, **ignoring wrapping**.
    public @NotNull Signal<Boolean> hasEarlier() {
        return hasEarlier;
    }

    /// How many items fit on one page, or 0 while no list set it.
    public @NotNull Signal<Integer> pageSize() {
        return pageSize;
    }

    /// Sets how many items fit on one page, for the list `binder` shows. Panes like [PagedList] call it while they
    /// are mounted, and [#unbind(Object)] when they go.
    ///
    /// @throws IllegalArgumentException if `size` is negative
    /// @throws IllegalStateException if another list of a different size is bound already
    public void bind(@NotNull Object binder, int size) {
        Objects.requireNonNull(binder, "binder");
        if (size < 0) {
            throw new IllegalArgumentException("A page size can't be negative, got " + size);
        }
        Object current = this.binder;
        if (current != null && current != binder && pageSize.peek() != size) {
            throw new IllegalStateException("This PageState already pages a list of " + pageSize.peek()
                    + " per page, so it can't also page one of " + size);
        }
        this.binder = binder;
        pageSize.set(size);
    }

    /// Lets go of the page size `binder` set, if it is still the one bound.
    public void unbind(@NotNull Object binder) {
        if (this.binder == binder) {
            this.binder = null;
        }
    }

    public void next() {
        int shown = current.peek();
        go(shown + 1 < count.peek() ? shown + 1 : wrapping.peek() ? 0 : shown);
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
}
