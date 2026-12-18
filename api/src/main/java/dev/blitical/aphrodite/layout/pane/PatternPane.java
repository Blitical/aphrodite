package dev.blitical.aphrodite.layout.pane;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.modifier.RegionPane;
import java.util.ArrayList;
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
/// - Every other character needs a binding or a region, or placing the pane throws.
/// - **A region** is every cell of one character, read left to right, then top to bottom. Content like a
///   [dev.blitical.aphrodite.layout.navigation.PagedList] flows through those cells, wherever they are.
///
/// ```java
/// ui.pane(PatternPane.<ItemCell>of(
///                 "#########",
///                 "#xxxxxxx#",
///                 "#<##B##>#")
///         .bind('#', Item.of(glass))
///         .bind('B', buyButton)
///         .bind('<', NavButtons.previous(pages, arrowLeft))
///         .bind('>', NavButtons.next(pages, arrowRight))
///         .region('x', PagedList.of(pages, products, Product::id, ProductIcons::of)), Position.ORIGIN);
/// ```
///
/// @param rows the pattern, one string per row
/// @param bindings the element each character stands for
/// @param regions the pane each region character's cells show
public record PatternPane<C>(@NotNull List<String> rows, @NotNull Map<Character, Element<C>> bindings,
        @NotNull Map<Character, Pane<C>> regions) implements Pane<C> {

    /// @throws IllegalArgumentException if `rows` is empty, every row is empty, or a character is both bound and a
    ///         region
    public PatternPane {
        rows = List.copyOf(rows);
        bindings = Map.copyOf(bindings);
        regions = Map.copyOf(regions);
        if (rows.isEmpty() || rows.stream().allMatch(String::isEmpty)) {
            throw new IllegalArgumentException("A pattern needs at least one cell");
        }
        for (Character symbol : regions.keySet()) {
            if (bindings.containsKey(symbol)) {
                throw new IllegalArgumentException("'" + symbol + "' can't be both an element and a region");
            }
        }
    }

    /// A pattern without regions.
    ///
    /// @throws IllegalArgumentException if `rows` is empty or every row is empty
    public PatternPane(@NotNull List<String> rows, @NotNull Map<Character, Element<C>> bindings) {
        this(rows, bindings, Map.of());
    }

    /// @throws IllegalArgumentException if `rows` is empty or every row is empty
    public static <C> @NotNull PatternPane<C> of(@NotNull String @NotNull ... rows) {
        return new PatternPane<>(Arrays.asList(rows), Map.of(), Map.of());
    }

    /// This pane, with `symbol` standing for `element`. Binding a symbol again replaces it.
    ///
    /// @throws IllegalArgumentException if `symbol` is a space or already a region
    public @NotNull PatternPane<C> bind(char symbol, @NotNull Element<C> element) {
        Objects.requireNonNull(element, "element");
        requireSymbol(symbol);
        Map<Character, Element<C>> extended = new HashMap<>(bindings);
        extended.put(symbol, element);
        return new PatternPane<>(rows, extended, regions);
    }

    /// This pane, with the cells of `symbol` showing `content` **as one row, in reading order**. Making a symbol a
    /// region again replaces it.
    ///
    /// @throws IllegalArgumentException if `symbol` is a space or already bound to an element
    public @NotNull PatternPane<C> region(char symbol, @NotNull Pane<C> content) {
        Objects.requireNonNull(content, "content");
        requireSymbol(symbol);
        Map<Character, Pane<C>> extended = new HashMap<>(regions);
        extended.put(symbol, content);
        return new PatternPane<>(rows, bindings, extended);
    }

    /// The cells of `symbol`, in reading order.
    public @NotNull List<Position> cellsOf(char symbol) {
        List<Position> cells = new ArrayList<>();
        for (int y = 0; y < rows.size(); y++) {
            String row = rows.get(y);
            for (int x = 0; x < row.length(); x++) {
                if (row.charAt(x) == symbol) {
                    cells.add(Position.of(x, y));
                }
            }
        }
        return cells;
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
                if (symbol == ' ' || regions.containsKey(symbol)) {
                    continue;
                }
                Element<C> element = bindings.get(symbol);
                if (element == null) {
                    throw new IllegalStateException("No element is bound to '" + symbol + "' in this pattern");
                }
                canvas.set(x, y, element);
            }
        }
        regions.forEach((symbol, content) -> new RegionPane<>(cellsOf(symbol), content).mount(canvas));
    }

    private void requireSymbol(char symbol) {
        if (symbol == ' ') {
            throw new IllegalArgumentException("A space always means an empty cell");
        }
    }
}
