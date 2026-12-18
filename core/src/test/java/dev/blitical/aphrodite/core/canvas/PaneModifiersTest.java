package dev.blitical.aphrodite.core.canvas;

import static dev.blitical.aphrodite.core.canvas.TestCanvas.text;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.event.TargetedEvent;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Flip;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.Rotation;
import dev.blitical.aphrodite.layout.pane.AnimatedPane;
import dev.blitical.aphrodite.layout.pane.PatternPane;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class PaneModifiersTest {

    private final PatternPane<String> abc = PatternPane.<String>of("abc")
            .bind('a', text("a"))
            .bind('b', text("b"))
            .bind('c', text("c"));

    @Test
    void rotatingTurnsTheAreaAndCellHandlersGetPaneCoordinates() {
        List<Position> hits = new ArrayList<>();
        TestCanvas test = new TestCanvas(1, 3);
        Pane<String> turned = abc
                .onCell(Poke.class, (poke, cell) -> {
                    hits.add(cell);
                    return Propagation.CONSUME;
                })
                .rotate(Rotation.CLOCKWISE_270);
        test.canvas().pane(turned, Position.ORIGIN);

        assertEquals(List.of("c", "b", "a"), test.watch().shown());

        test.session.dispatch(new Poke(TestCanvas.viewer(), Target.slot(0)), 0);
        assertEquals(List.of(Position.of(2, 0)), hits);
    }

    @Test
    void flippingNestedPanesMirrorsThemToo() {
        TestCanvas test = new TestCanvas(4, 1);
        Pane<String> nested = canvas -> canvas.pane(abc, Position.of(1, 0));
        test.canvas().pane(nested.flip(Flip.HORIZONTAL));

        assertEquals(List.of("c", "b", "a", ""), test.watch().shown());
    }

    @Test
    void maskedCellsShowTheLayerBelow() {
        TestCanvas test = new TestCanvas(3, 1);
        test.canvas().pane(Pane.filled(text("bg")));
        test.canvas().pane(Pane.filled(text("x")).mask("101"), Position.ORIGIN, Area.of(3, 1), 1);

        assertEquals(List.of("x", "bg", "x"), test.watch().shown());
    }

    @Test
    void maskedCellsReceiveNoPaneEvents() {
        List<Position> hits = new ArrayList<>();
        TestCanvas test = new TestCanvas(2, 1);
        test.canvas().pane(Pane.<String>empty()
                .onCell(Poke.class, (poke, cell) -> {
                    hits.add(cell);
                    return Propagation.CONSUME;
                })
                .mask("01"));

        test.session.dispatch(new Poke(TestCanvas.viewer(), Target.slot(0)), 0);
        test.session.dispatch(new Poke(TestCanvas.viewer(), Target.slot(1)), 1);
        assertEquals(List.of(Position.of(1, 0)), hits);
    }

    @Test
    void oneShotAnimationStopsItsTimerOnTheLastFrame() {
        TestCanvas test = new TestCanvas(1, 1);
        test.canvas().pane(AnimatedPane.of(1, Pane.filled(text("one")), Pane.filled(text("two"))).once());
        test.watch();

        test.domain.advance(20);
        assertEquals(List.of("two"), test.shown());
        assertEquals(0, test.domain.pendingTimers());
    }

    @Test
    void fillSitsBelowTheContentAndBorderAboveIt() {
        TestCanvas test = new TestCanvas(3, 3);
        Pane<String> content = canvas -> {
            canvas.set(0, 0, text("corner"));
            canvas.set(1, 1, text("center"));
        };
        test.canvas().pane(content.fill(text("f")).border(text("b")));

        assertEquals(List.of("b", "b", "b", "b", "center", "b", "b", "b", "b"), test.watch().shown());
    }

    private record Poke(@NotNull Player viewer, @NotNull Target target) implements TargetedEvent {
    }
}
