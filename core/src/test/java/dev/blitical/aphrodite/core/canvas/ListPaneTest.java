package dev.blitical.aphrodite.core.canvas;

import static dev.blitical.aphrodite.core.canvas.TestCanvas.PASS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.event.ViewerEvent;
import dev.blitical.aphrodite.layout.pane.ListPane;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class ListPaneTest {

    private final TestCanvas test = new TestCanvas(3, 1);
    private final MutableSignal<List<String>> items = test.scope.signal(List.of("a", "b", "c"));
    private final List<String> rendered = new ArrayList<>();
    private final List<String> closed = new ArrayList<>();

    private final List<String> heard = new ArrayList<>();

    ListPaneTest() {
        test.canvas().pane(ListPane.ofItems(items, item -> item, item -> context -> {
            rendered.add(item);
            context.onCleanup(() -> closed.add(item));
            context.on(Ping.class, ping -> {
                heard.add(item);
                return Propagation.PASS;
            });
            if (item.equals("broken")) {
                throw new IllegalStateException("render failed");
            }
            return Signal.constant(item);
        }));
        test.watch();
    }

    @Test
    void failedRowMountClosesItsScopeAndRemovesItsHandlers() {
        items.set(List.of("a", "broken"));
        test.shown();

        assertInstanceOf(IllegalStateException.class, test.domain.errors.getFirst());
        assertEquals(List.of("broken"), closed);

        test.session.dispatch(new Ping(TestCanvas.viewer()), -1);
        assertEquals(Set.of("a", "b", "c"), Set.copyOf(heard));
    }

    @Test
    void replacingOneItemUpdatesOnlyItsCellAndClosesTheOldRow() {
        items.set(List.of("a", "x", "c"));

        assertEquals(List.of("a", "x", "c"), test.shown());
        assertEquals(List.of("a", "b", "c", "x"), rendered);
        assertEquals(List.of("b"), closed);
        assertEquals(1, test.runs(0));
        assertEquals(2, test.runs(1));
        assertEquals(1, test.runs(2));
    }

    @Test
    void movedRowsKeepTheirElementAndOverflowIsNotRendered() {
        items.set(List.of("c", "a", "b", "d"));

        assertEquals(List.of("c", "a", "b"), test.shown());
        assertEquals(List.of("a", "b", "c"), rendered);
        assertEquals(List.of(), closed);

        items.set(List.of("b"));

        assertEquals(List.of("b", PASS, PASS), test.shown());
        assertEquals(Set.of("a", "c"), Set.copyOf(closed));
    }

    private record Ping(@NotNull Player viewer) implements ViewerEvent {
    }
}
