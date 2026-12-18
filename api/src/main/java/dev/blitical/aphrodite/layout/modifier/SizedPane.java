package dev.blitical.aphrodite.layout.modifier;

import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A pane made of a mount function and a fixed [#size()], so **modifiers keep the size of the pane they wrap**.
record SizedPane<C>(@Nullable Area size, @NotNull Consumer<Canvas<C>> body) implements Pane<C> {

    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        body.accept(canvas);
    }
}
