package dev.blitical.aphrodite.layout.pane;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A pane that shows **one page at a time**, chosen by a page number signal (starting at 0).
///
/// - **Only the shown page exists.** Switching pages closes the old page and everything in it.
/// - State that must survive a page switch belongs in a parent scope, for example an
///   [dev.blitical.aphrodite.element.InputState] created in the screen setup.
/// - A page number without a page shows nothing, so the layers below show through.
///
/// ```java
/// MutableSignal<Integer> page = ui.signal(0);
/// Pages<ItemCell> pages = Pages.<ItemCell>of(page)
///         .page(settingsPane)
///         .pageFrom(context -> statsPane(context.viewer()));
/// ```
///
/// @param current the number of the page to show
/// @param source creates a page each time it is shown
public record Pages<C>(@NotNull Signal<Integer> current, @NotNull Source<C> source) implements Pane<C> {

    public Pages {
        Objects.requireNonNull(current, "current");
        Objects.requireNonNull(source, "source");
    }

    /// No pages yet. Add them with [#page(Pane)] and [#pageFrom(Function)].
    public static <C> @NotNull Pages<C> of(@NotNull Signal<Integer> page) {
        return new Pages<>(page, new Fixed<>(List.of()));
    }

    /// Splits `items` into pages of `perPage` items, each shown like a [ListPane].
    ///
    /// Use [#pageCount(int, int)] to work out how many pages there are, for example to hide a "next" button.
    ///
    /// @throws IllegalArgumentException if `perPage` is less than 1
    public static <T, C> @NotNull Pages<C> split(@NotNull Signal<Integer> page, @NotNull Signal<List<T>> items,
            int perPage, @NotNull Function<? super T, ?> key,
            @NotNull Function<? super T, ? extends Element<C>> render) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(render, "render");
        if (perPage < 1) {
            throw new IllegalArgumentException("perPage must be at least 1, got " + perPage);
        }
        return new Pages<>(page, (index, context) -> {
            if (index < 0) {
                return null;
            }
            Signal<List<T>> slice = context.computed(() -> slice(items.get(), index, perPage));
            return ListPane.ofItems(slice, key, render);
        });
    }

    /// How many pages `itemCount` items fill. **Never less than 1**, so an empty list still has one empty page.
    ///
    /// @throws IllegalArgumentException if `perPage` is less than 1
    public static int pageCount(int itemCount, int perPage) {
        if (perPage < 1) {
            throw new IllegalArgumentException("perPage must be at least 1, got " + perPage);
        }
        return Math.max(1, Math.ceilDiv(Math.max(0, itemCount), perPage));
    }

    /// These pages plus `pane` as the next page.
    ///
    /// @throws IllegalStateException if these pages came from [#split(Signal, Signal, int, Function, Function)] or a
    ///         custom [Source]
    public @NotNull Pages<C> page(@NotNull Pane<C> pane) {
        Objects.requireNonNull(pane, "pane");
        return pageFrom(context -> pane);
    }

    /// These pages plus a page that `factory` creates **each time it is shown**, in that page's own context.
    ///
    /// @throws IllegalStateException if these pages came from [#split(Signal, Signal, int, Function, Function)] or a
    ///         custom [Source]
    public @NotNull Pages<C> pageFrom(@NotNull Function<? super RenderContext, ? extends Pane<C>> factory) {
        Objects.requireNonNull(factory, "factory");
        if (!(source instanceof Fixed<C> fixed)) {
            throw new IllegalStateException("Pages can only be added to pages created with Pages.of(page)");
        }
        List<Function<? super RenderContext, ? extends Pane<C>>> extended = new ArrayList<>(fixed.pages());
        extended.add(factory);
        return new Pages<>(current, new Fixed<>(extended));
    }

    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        SwitchPane.<Integer, C>of(current, source::page).mount(canvas);
    }

    private static <T> @NotNull List<T> slice(@NotNull List<T> items, int index, int perPage) {
        int from = (int) Math.min(items.size(), (long) index * perPage);
        int to = Math.min(items.size(), from + perPage);
        return List.copyOf(items.subList(from, to));
    }

    /// Creates the page for a page number.
    @FunctionalInterface
    public interface Source<C> {

        /// The pane for page `index`, created in the page's own `context`, or `null` if there is no such page.
        @Nullable Pane<C> page(int index, @NotNull RenderContext context);
    }

    private record Fixed<C>(@NotNull List<Function<? super RenderContext, ? extends Pane<C>>> pages)
            implements Source<C> {

        private Fixed {
            pages = List.copyOf(pages);
        }

        @Override
        public @Nullable Pane<C> page(int index, @NotNull RenderContext context) {
            if (index < 0 || index >= pages.size()) {
                return null;
            }
            return Objects.requireNonNull(pages.get(index).apply(context), "A page factory returned null");
        }
    }
}
