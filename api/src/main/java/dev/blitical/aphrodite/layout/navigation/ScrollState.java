package dev.blitical.aphrodite.layout.navigation;

import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// **How far a [dev.blitical.aphrodite.layout.pane.ScrollPane] is scrolled**, shared with its buttons.
///
/// - [#position()] is the content cell in the window's top-left corner, **always kept inside the content**.
/// - The window size comes from the scroll pane showing it, so buttons know when the end is reached.
/// - Create it in the screen setup, so it survives page switches. Owning thread only.
///
/// ```java
/// ScrollState scroll = ScrollState.of(ui, Area.of(9, 20));
/// ui.pane(ScrollPane.of(bigMap, scroll), Position.ORIGIN, Area.of(9, 5));
/// ui.slot(53, NavButtons.scroll(scroll, ScrollDirection.DOWN, arrowDown));
/// ```
public final class ScrollState {

    private final @NotNull Area content;
    private final @NotNull MutableSignal<Position> wanted;
    private final @NotNull MutableSignal<Area> window;
    private final @NotNull Signal<Position> limit;
    private final @NotNull Signal<Position> position;
    private final @NotNull Map<ScrollDirection, Signal<Boolean>> canScroll = new EnumMap<>(ScrollDirection.class);
    private int step = 1;

    private ScrollState(@NotNull Scope scope, @NotNull Area content) {
        this.content = Objects.requireNonNull(content, "content");
        this.wanted = scope.signal(Position.ORIGIN);
        this.window = scope.signal(content);
        this.limit = scope.computed(() -> Position.of(Math.max(0, content.width() - window.get().width()),
                Math.max(0, content.height() - window.get().height())));
        this.position = scope.computed(() -> clamp(wanted.get(), limit.get()));
        for (ScrollDirection direction : ScrollDirection.values()) {
            canScroll.put(direction, scope.computed(() -> !clamp(position.get().plus(direction.step()), limit.get())
                    .equals(position.get())));
        }
    }

    /// Scrolls through content `content` cells big.
    public static @NotNull ScrollState of(@NotNull Scope scope, @NotNull Area content) {
        return new ScrollState(scope, content);
    }

    /// Makes each scroll move `cells` cells, like a whole page of rows at once.
    ///
    /// @throws IllegalArgumentException if `cells` is less than 1
    public @NotNull ScrollState step(int cells) {
        if (cells < 1) {
            throw new IllegalArgumentException("A scroll step is at least 1 cell, got " + cells);
        }
        step = cells;
        return this;
    }

    public @NotNull Area content() {
        return content;
    }

    public @NotNull Signal<Position> position() {
        return position;
    }

    /// Sets how big the window onto the content is. Scroll panes call it.
    public void window(@NotNull Area area) {
        window.set(Objects.requireNonNull(area, "area"));
    }

    /// Whether scrolling `direction` would show anything new.
    public @NotNull Signal<Boolean> canScroll(@NotNull ScrollDirection direction) {
        return Objects.requireNonNull(canScroll.get(Objects.requireNonNull(direction, "direction")));
    }

    /// Moves one step `direction`.
    public void scroll(@NotNull ScrollDirection direction) {
        Position move = direction.step();
        to(position.peek().plus(Position.of(move.x() * step, move.y() * step)));
    }

    /// Moves as far as possible `direction`.
    public void scrollToEnd(@NotNull ScrollDirection direction) {
        Position at = position.peek();
        Position end = limit.peek();
        to(switch (direction) {
            case UP -> Position.of(at.x(), 0);
            case DOWN -> Position.of(at.x(), end.y());
            case LEFT -> Position.of(0, at.y());
            case RIGHT -> Position.of(end.x(), at.y());
        });
    }

    /// Shows the content from `at`, kept inside the content.
    public void to(@NotNull Position at) {
        wanted.set(clamp(Objects.requireNonNull(at, "at"), limit.peek()));
    }

    private static @NotNull Position clamp(@NotNull Position at, @NotNull Position end) {
        return Position.of(Math.clamp(at.x(), 0, end.x()), Math.clamp(at.y(), 0, end.y()));
    }
}
