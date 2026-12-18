package dev.blitical.aphrodite.layout.modifier;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.Modifier;
import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.CellHandler;
import dev.blitical.aphrodite.layout.Flip;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Mask;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.PaneModifier;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.Rotation;
import dev.blitical.aphrodite.layout.reveal.Reveal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/// The ready-made [PaneModifier]s behind [Pane#fill(Element)], [Pane#rotate(Rotation)] and the rest.
///
/// - Use the [Pane] methods for everyday code, and these to **build and share your own modifier stacks**.
/// - Every modifier is **built only on [Canvas]**, the same API your own panes and modifiers use.
///
/// ```java
/// PaneModifier<ItemCell> framed = PaneModifiers.<ItemCell>inset(1).andThen(PaneModifiers.border(Item.of(glass)));
/// ui.pane(shop.with(framed));
/// ```
public final class PaneModifiers {

    private static final int BELOW_EVERYTHING = Integer.MIN_VALUE;
    private static final int ABOVE_EVERYTHING = Integer.MAX_VALUE;

    private PaneModifiers() {
    }

    /// Shows `element` in every cell **below** the pane's content.
    public static <C> @NotNull PaneModifier<C> fill(@NotNull Element<C> element) {
        Objects.requireNonNull(element, "element");
        return pane -> sized(pane, canvas -> {
            for (int y = 0; y < canvas.height(); y++) {
                for (int x = 0; x < canvas.width(); x++) {
                    canvas.set(x, y, element, BELOW_EVERYTHING);
                }
            }
            pane.mount(canvas);
        });
    }

    /// Shows `element` in every cell along the edge, **on top of** the pane's content.
    public static <C> @NotNull PaneModifier<C> border(@NotNull Element<C> element) {
        Objects.requireNonNull(element, "element");
        return pane -> sized(pane, canvas -> {
            pane.mount(canvas);
            int right = canvas.width() - 1;
            int bottom = canvas.height() - 1;
            for (int y = 0; y <= bottom; y++) {
                for (int x = 0; x <= right; x++) {
                    if (x == 0 || y == 0 || x == right || y == bottom) {
                        canvas.set(x, y, element, ABOVE_EVERYTHING);
                    }
                }
            }
        });
    }

    public static <C> @NotNull PaneModifier<C> rotate(@NotNull Rotation rotation) {
        Transform transform = Transform.of(Objects.requireNonNull(rotation, "rotation"));
        return pane -> TransformedCanvas.transform(pane, transform);
    }

    public static <C> @NotNull PaneModifier<C> flip(@NotNull Flip flip) {
        Transform transform = Transform.of(Objects.requireNonNull(flip, "flip"));
        return pane -> TransformedCanvas.transform(pane, transform);
    }

    /// Hides the cells `mask` marks with `0`. Hidden cells pass and receive no events.
    public static <C> @NotNull PaneModifier<C> mask(@NotNull Mask mask) {
        Objects.requireNonNull(mask, "mask");
        Signal<Position> origin = Signal.constant(Position.ORIGIN);
        return pane -> MaskedCanvas.mask(pane, mask, origin, origin);
    }

    /// Uncovers the pane **one wave of cells at a time** each time it is placed, as `reveal` describes.
    public static <C> @NotNull PaneModifier<C> reveal(@NotNull Reveal<C> reveal) {
        Objects.requireNonNull(reveal, "reveal");
        return pane -> RevealCanvas.reveal(pane, reveal);
    }

    /// Leaves `cells` empty cells on every side.
    ///
    /// @throws IllegalArgumentException if `cells` is negative
    public static <C> @NotNull PaneModifier<C> inset(int cells) {
        if (cells < 0) {
            throw new IllegalArgumentException("cells can't be negative, got " + cells);
        }
        return pane -> {
            Area inner = pane.size();
            Area outer = inner == null ? null : Area.of(inner.width() + 2 * cells, inner.height() + 2 * cells);
            return new SizedPane<>(outer, canvas -> {
                int width = canvas.width() - 2 * cells;
                int height = canvas.height() - 2 * cells;
                if (width > 0 && height > 0) {
                    canvas.pane(pane, Position.of(cells, cells), Area.of(width, height));
                }
            });
        };
    }

    /// Repeats the pane in tiles of `tile` size. Tiles that don't fit are cut off.
    public static <C> @NotNull PaneModifier<C> tile(@NotNull Area tile) {
        Objects.requireNonNull(tile, "tile");
        return pane -> new SizedPane<>(null, canvas -> {
            for (int y = 0; y < canvas.height(); y += tile.height()) {
                for (int x = 0; x < canvas.width(); x += tile.width()) {
                    canvas.pane(pane, Position.of(x, y), tile);
                }
            }
        });
    }

    /// Shifts the pane's content by `offset`, following the signal.
    public static <C> @NotNull PaneModifier<C> offset(@NotNull Signal<Position> offset) {
        Objects.requireNonNull(offset, "offset");
        return pane -> sized(pane, canvas -> {
            LayerHandle content = canvas.pane(pane);
            canvas.effect(() -> content.moveTo(offset.get()));
        });
    }

    /// Applies `modifier` to every element in the pane, nested panes included.
    public static <C> @NotNull PaneModifier<C> each(@NotNull Modifier<C> modifier) {
        Objects.requireNonNull(modifier, "modifier");
        return pane -> sized(pane, canvas -> pane.mount(new EachCanvas<>(canvas, modifier)));
    }

    /// Subscribes `handler` for the whole pane.
    ///
    /// - Targeted events reach it **after every element in the pane** passed on them.
    /// - Among pane handlers, **the outermost modifier runs first**, like element modifiers.
    public static <C, E> @NotNull PaneModifier<C> on(@NotNull Class<E> type,
            @NotNull EventHandler<? super E> handler) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(handler, "handler");
        return pane -> sized(pane, canvas -> {
            canvas.on(type, handler);
            pane.mount(canvas);
        });
    }

    /// Like [#on(Class, EventHandler)], and tells `handler` which cell of the pane was hit.
    public static <C, E> @NotNull PaneModifier<C> onCell(@NotNull Class<E> type,
            @NotNull CellHandler<? super E> handler) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(handler, "handler");
        return pane -> sized(pane, canvas -> {
            canvas.onCell(type, handler);
            pane.mount(canvas);
        });
    }

    private static <C> @NotNull Pane<C> sized(@NotNull Pane<C> pane, @NotNull Consumer<Canvas<C>> body) {
        return new SizedPane<>(pane.size(), body);
    }
}
