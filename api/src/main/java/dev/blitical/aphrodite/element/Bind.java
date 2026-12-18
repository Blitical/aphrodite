package dev.blitical.aphrodite.element;

import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.function.BiFunction;
import org.jetbrains.annotations.NotNull;

/// Connects an element to **state that lives outside it**, like an [InputState] from a parent scope.
public final class Bind {

    private Bind() {
    }

    /// A modifier that **shows `state` on the element** it wraps.
    ///
    /// - `view` gets the element's output and the current state, and returns the output to show.
    /// - It re-runs whenever either of them changes.
    /// - The state itself lives elsewhere, so **it survives the element closing**, for example on a page switch.
    ///
    /// ```java
    /// Item.of(searchIcon).with(Bind.to(query, (cell, text) -> cell.mapItem(item -> named(item, text))));
    /// ```
    public static <O, T> @NotNull Modifier<O> to(@NotNull Signal<T> state,
            @NotNull BiFunction<? super O, ? super T, ? extends O> view) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(view, "view");
        return element -> context -> {
            Signal<O> inner = element.render(context);
            return context.computed(() -> view.apply(inner.get(), state.get()));
        };
    }
}
