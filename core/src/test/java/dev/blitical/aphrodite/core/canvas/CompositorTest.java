package dev.blitical.aphrodite.core.canvas;

import static dev.blitical.aphrodite.core.canvas.TestCanvas.PASS;
import static dev.blitical.aphrodite.core.canvas.TestCanvas.text;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.blitical.aphrodite.core.reactive.graph.SignalNode;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.reactive.MutableSignal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class CompositorTest {

    @Test
    void highestLayerWinsPassShowsThroughAndOpaqueBlocks() {
        TestCanvas test = new TestCanvas(4, 1);
        test.canvas().pane(Pane.filled(text("bg")));
        test.canvas().set(0, 0, text("top"), 1);
        test.canvas().set(1, 0, text(PASS), 1);
        test.canvas().set(2, 0, text("_"), 1);
        test.canvas().set(3, 0, text("first"), 0);
        test.canvas().set(3, 0, text("later"), 0);

        assertEquals(List.of("top", "bg", "_", "later"), test.watch().shown());
    }

    @Test
    void occludedLayerIsNotSubscribedUntilUncovered() {
        TestCanvas test = new TestCanvas(1, 1);
        MutableSignal<String> background = test.scope.signal("bg");
        MutableSignal<String> foreground = test.scope.signal("button");
        test.canvas().set(0, 0, context -> background, 0);
        test.canvas().set(0, 0, context -> foreground, 1);
        test.watch();

        background.set("animated");
        assertEquals(List.of("button"), test.shown());
        assertEquals(0, ((SignalNode<?>) background).observerCount());
        assertEquals(1, test.runs(0));

        foreground.set(PASS);
        assertEquals(List.of("animated"), test.shown());
        assertEquals(1, ((SignalNode<?>) background).observerCount());
    }

    @Test
    void movingAndHidingLayersRecomposites() {
        TestCanvas test = new TestCanvas(2, 1);
        test.canvas().set(0, 0, text("bg"));
        test.canvas().set(1, 0, text("bg"));
        LayerHandle handle = test.canvas().set(0, 0, text("top"), 1);
        test.watch();

        handle.moveTo(1, 0);
        assertEquals(List.of("bg", "top"), test.shown());

        handle.visible(false);
        assertEquals(List.of("bg", "bg"), test.shown());
    }
}
