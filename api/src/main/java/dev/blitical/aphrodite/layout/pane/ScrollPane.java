package dev.blitical.aphrodite.layout.pane;

import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.navigation.ScrollState;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// A window onto **content bigger than the window**. The scroll signal says which part shows.
///
/// - `scroll` is the content cell shown in the window's top-left corner.
/// - It is **kept inside the content**, so scrolling past the end shows the last part, never empty space.
/// - The content stays mounted while scrolling, so its state survives.
///
/// ```java
/// MutableSignal<Position> scroll = ui.signal(Position.ORIGIN);
/// ui.pane(ScrollPane.of(bigMap, Area.of(9, 20), scroll), Position.ORIGIN, Area.of(9, 5));
/// scroll.update(at -> at.plus(Position.of(0, 1))); // one row down
/// ```
///
/// @param content the content to scroll through
/// @param contentArea how big the content is
/// @param scroll the content cell shown in the top-left corner
public record ScrollPane<C>(@NotNull Pane<C> content, @NotNull Area contentArea, @NotNull Signal<Position> scroll)
        implements Pane<C> {

    public ScrollPane {
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(contentArea, "contentArea");
        Objects.requireNonNull(scroll, "scroll");
    }

    public static <C> @NotNull ScrollPane<C> of(@NotNull Pane<C> content, @NotNull Area contentArea,
            @NotNull Signal<Position> scroll) {
        return new ScrollPane<>(content, contentArea, scroll);
    }

    /// A window onto `content` that **follows `scroll`**, and tells it how big the window is, so scroll buttons know
    /// where the end is.
    public static <C> @NotNull Pane<C> of(@NotNull Pane<C> content, @NotNull ScrollState scroll) {
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(scroll, "scroll");
        return canvas -> {
            scroll.window(canvas.area());
            of(content, scroll.content(), scroll.position()).mount(canvas);
        };
    }

    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        LayerHandle placed = canvas.pane(content, Position.ORIGIN, contentArea);
        int maxX = Math.max(0, contentArea.width() - canvas.width());
        int maxY = Math.max(0, contentArea.height() - canvas.height());
        canvas.effect(() -> {
            Position at = scroll.get();
            placed.moveTo(-Math.clamp(at.x(), 0, maxX), -Math.clamp(at.y(), 0, maxY));
        });
    }
}
