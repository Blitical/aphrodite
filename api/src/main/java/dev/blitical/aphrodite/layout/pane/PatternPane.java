package dev.blitical.aphrodite.layout.pane;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// A pane **drawn as text**, like a crafting recipe: each character stands for the element bound to it.
///
/// - A space is an empty cell.
/// - **Its size comes from the pattern**, so it can be placed without an [Area].
/// - Every other character needs a binding, or placing the pane throws.
///
/// ```java
/// ui.pane(PatternPane.<ItemCell>of(
///                 "#########",
///                 "#   B   #",
///                 "#########")
///         .bind('#', Item.of(glass))
///         .bind('B', buyButton), Position.ORIGIN);
/// ```
///
/// @param rows the pattern, one string per row
/// @param bindings the element each character stands for
public record PatternPane<C>(@NotNull List<String> rows, @NotNull Map<Character, Element<C>> bindings)
        implements Pane<C> {

    /// @throws IllegalArgumentException if `rows` is empty or every row is empty
    public PatternPane {
        rows = List.copyOf(rows);
        bindings = Map.copyOf(bindings);
        if (rows.stream().allMatch(String::isEmpty)) {
            throw new IllegalArgumentException("A pattern needs at least one cell");
        }
    }

    /// @throws IllegalArgumentException if `rows` is empty or every row is empty
    public static <C> @NotNull PatternPane<C> of(@NotNull String @NotNull ... rows) {
        return new PatternPane<>(Arrays.asList(rows), Map.of());
    }

    /// This pane, with `symbol` standing for `element`. Binding a symbol again replaces it.
    ///
    /// @throws IllegalArgumentException if `symbol` is a space
    public @NotNull PatternPane<C> bind(char symbol, @NotNull Element<C> element) {
        Objects.requireNonNull(element, "element");
        if (symbol == ' ') {
            throw new IllegalArgumentException("A space always means an empty cell");
        }
        Map<Character, Element<C>> extended = new HashMap<>(bindings);
        extended.put(symbol, element);
        return new PatternPane<>(rows, extended);
    }

    @Override
    public @NotNull Area size() {
        int width = 0;
        for (String row : rows) {
            width = Math.max(width, row.length());
        }
        return Area.of(width, rows.size());
    }

    /// @throws IllegalStateException if a character in the pattern has no binding
    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        int height = Math.min(rows.size(), canvas.height());
        for (int y = 0; y < height; y++) {
            String row = rows.get(y);
            int width = Math.min(row.length(), canvas.width());
            for (int x = 0; x < width; x++) {
                char symbol = row.charAt(x);
                if (symbol == ' ') {
                    continue;
                }
                Element<C> element = bindings.get(symbol);
                if (element == null) {
                    throw new IllegalStateException("No element is bound to '" + symbol + "' in this pattern");
                }
                canvas.set(x, y, element);
            }
        }
    }
}
