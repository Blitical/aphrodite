package dev.blitical.aphrodite.element;

import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// Something that **draws one cell** of a screen.
///
/// - [#render(RenderContext)] runs **once**, when the element appears. The signal it returns does every later update.
/// - When the element disappears (page switch, list row removed, screen closed), its context closes and everything it
///   created stops.
/// - `O` is what it draws, like [dev.blitical.aphrodite.inventory.ItemCell] for inventory cells.
///
/// ```java
/// Element<ItemCell> counter = context -> {
///     MutableSignal<Integer> clicks = context.signal(0);
///     context.on(InventoryClick.class, click -> {
///         clicks.update(count -> count + 1);
///         return Propagation.CONSUME;
///     });
///     return context.computed(() -> ItemCell.item(counterIcon(clicks.get())));
/// };
/// ```
@FunctionalInterface
public interface Element<O> {

    @NotNull Signal<O> render(@NotNull RenderContext context);

    /// This element wrapped in `modifier`.
    ///
    /// **The last modifier you add is the outermost one:** in `element.with(a).with(b)`, `b` wraps `a`, so `b` sees
    /// events first.
    default @NotNull Element<O> with(@NotNull Modifier<O> modifier) {
        Objects.requireNonNull(modifier, "modifier");
        return Objects.requireNonNull(modifier.modify(this), "The modifier returned null");
    }
}
