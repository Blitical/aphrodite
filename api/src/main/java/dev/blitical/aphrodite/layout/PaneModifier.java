package dev.blitical.aphrodite.layout;

import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// Wraps a [Pane] in extra behaviour, **just like a [dev.blitical.aphrodite.element.Modifier] wraps an element**.
///
/// - Ready-made ones live in [dev.blitical.aphrodite.layout.modifier.PaneModifiers].
/// - Apply one with [Pane#with(PaneModifier)].
/// - **Keep the pane's size** if the wrapper doesn't change it, by returning a pane whose [Pane#size()] is the
///   wrapped pane's.
@FunctionalInterface
public interface PaneModifier<C> {

    @NotNull Pane<C> modify(@NotNull Pane<C> pane);

    /// This modifier followed by `next`, so `next` ends up outermost.
    default @NotNull PaneModifier<C> andThen(@NotNull PaneModifier<C> next) {
        Objects.requireNonNull(next, "next");
        return pane -> next.modify(modify(pane));
    }
}
