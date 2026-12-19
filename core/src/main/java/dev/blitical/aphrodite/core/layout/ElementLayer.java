package dev.blitical.aphrodite.core.layout;

import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.core.event.HandlerChain;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A rendered element: one cell showing its output signal.
///
/// **While it passes, it is invisible to events too**, so a hidden button never reacts to clicks.
public final class ElementLayer<C> implements Layer<C> {

    private final @NotNull Signal<C> output;
    private final @NotNull HandlerChain handlers;
    private final @NotNull Transparency<C> transparency;

    public ElementLayer(@NotNull Signal<C> output, @NotNull HandlerChain handlers,
            @NotNull Transparency<C> transparency) {
        this.output = Objects.requireNonNull(output, "output");
        this.handlers = Objects.requireNonNull(handlers, "handlers");
        this.transparency = Objects.requireNonNull(transparency, "transparency");
    }

    @Override
    public @NotNull C read(int x, int y) {
        return output.get();
    }

    @Override
    public @NotNull Propagation route(int x, int y, @NotNull Dispatch dispatch) {
        return transparency.isPass(output.peek()) ? Propagation.PASS : handlers.dispatch(dispatch, Position.ORIGIN);
    }

    /// Offers the event to its handlers **whatever it shows now**. For screens that already checked it showed when
    /// the player acted on it, like a dialog button whose click also changed what it shows. **Untracked.**
    public @NotNull Propagation deliver(@NotNull Dispatch dispatch) {
        return handlers.dispatch(dispatch, Position.ORIGIN);
    }

    @Override
    public @Nullable Object ownerAt(int x, int y) {
        return transparency.isPass(output.peek()) ? null : this;
    }
}
