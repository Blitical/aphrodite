package dev.blitical.aphrodite.element;

import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import org.jetbrains.annotations.NotNull;

/// Wraps an [Element] to **change what it draws or how it reacts**.
///
/// - Apply one with [Element#with(Modifier)].
/// - A modifier is "outer" because its `render` **subscribes its handlers before rendering the element it wraps**.
///   Handlers run in subscription order, so outer modifiers see events first. Write your own modifiers the same way.
///
/// ```java
/// Modifier<ItemCell> glowing = Modifier.mapping(cell -> cell.mapItem(Items::withGlint));
/// ```
@FunctionalInterface
public interface Modifier<O> {

    @NotNull Element<O> modify(@NotNull Element<O> element);

    /// A modifier that **changes the output** of the element it wraps.
    ///
    /// - `mapper` runs inside a computed, so signals read in it are tracked.
    /// - **Each modifier is its own computed:** a change only this mapper reads doesn't re-render the element inside.
    ///
    /// ```java
    /// Modifier<ItemCell> sold = Modifier.mapping(cell -> stock.get() == 0 ? soldOut(cell) : cell);
    /// ```
    static <O> @NotNull Modifier<O> mapping(@NotNull UnaryOperator<O> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return element -> context -> {
            Signal<O> inner = element.render(context);
            return context.computed(() -> mapper.apply(inner.get()));
        };
    }

    /// A modifier that applies `mapper` **only while `condition` is `true`**, and shows the output unchanged
    /// otherwise.
    ///
    /// ```java
    /// Modifier<ItemCell> highlight = Modifier.when(selected, ItemStyles::glow);
    /// ```
    static <O> @NotNull Modifier<O> when(@NotNull Signal<Boolean> condition, @NotNull UnaryOperator<O> mapper) {
        Objects.requireNonNull(condition, "condition");
        Objects.requireNonNull(mapper, "mapper");
        return mapping(output -> condition.get() ? mapper.apply(output) : output);
    }

    /// A modifier that applies `mapper` with the value **while `source` holds one**, like a
    /// [dev.blitical.aphrodite.reactive.time.Flash], and shows the output unchanged otherwise.
    ///
    /// ```java
    /// Modifier<ItemCell> error = Modifier.whenPresent(flash, (cell, message) -> withLore(cell, message));
    /// ```
    static <O, T> @NotNull Modifier<O> whenPresent(@NotNull Signal<Optional<T>> source,
            @NotNull BiFunction<? super O, ? super T, ? extends O> mapper) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(mapper, "mapper");
        return mapping(output -> {
            Optional<T> shown = source.get();
            return shown.isPresent() ? mapper.apply(output, shown.get()) : output;
        });
    }

    /// A modifier that **subscribes `handler`** to events of `type` aimed at the element it wraps.
    ///
    /// - `type` can be any event class, see [RenderContext#on(Class, EventHandler)].
    /// - The handler is subscribed before the wrapped element renders, so it sees events before the element does.
    static <O, E> @NotNull Modifier<O> on(@NotNull Class<E> type, @NotNull EventHandler<? super E> handler) {
        Objects.requireNonNull(handler, "handler");
        return on(type, ListenOptions.DEFAULT, (event, delivery) -> handler.handle(event));
    }

    /// Like [#on(Class, EventHandler)], and tells `handler` [how the event arrived](DeliveryHandler), including the
    /// live inventory slot it reached.
    static <O, E> @NotNull Modifier<O> on(@NotNull Class<E> type, @NotNull DeliveryHandler<? super E> handler) {
        return on(type, ListenOptions.DEFAULT, handler);
    }

    /// Like [#on(Class, DeliveryHandler)], with [ListenOptions] for bridged events, like a Bukkit priority.
    static <O, E> @NotNull Modifier<O> on(@NotNull Class<E> type, @NotNull ListenOptions options,
            @NotNull DeliveryHandler<? super E> handler) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(handler, "handler");
        return element -> context -> {
            context.on(type, options, handler);
            return element.render(context);
        };
    }
}
