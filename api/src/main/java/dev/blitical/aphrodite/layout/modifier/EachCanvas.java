package dev.blitical.aphrodite.layout.modifier;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.Modifier;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import org.jetbrains.annotations.NotNull;

/// The canvas behind [PaneModifiers#each(Modifier)]: wraps **every element placed on it**, nested panes included.
final class EachCanvas<C> extends ForwardingCanvas<C> {

    private final @NotNull Modifier<C> modifier;

    EachCanvas(@NotNull Canvas<C> delegate, @NotNull Modifier<C> modifier) {
        super(delegate);
        this.modifier = modifier;
    }

    @Override
    public @NotNull LayerHandle set(int x, int y, @NotNull Element<C> element, int z) {
        return delegate.set(x, y, element.with(modifier), z);
    }

    @Override
    public @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position, @NotNull Area area, int z) {
        return delegate.pane(pane.each(modifier), position, area, z);
    }
}
