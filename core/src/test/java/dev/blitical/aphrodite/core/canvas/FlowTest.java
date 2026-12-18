package dev.blitical.aphrodite.core.canvas;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Mask;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.pane.Flow;
import java.util.List;
import org.junit.jupiter.api.Test;

final class FlowTest {

    @Test
    void gapsLeaveCellsFreeAndAShortLastLineIsCentered() {
        Flow flow = Flow.rows().gap(1).align(Flow.Alignment.CENTER);

        assertEquals(6, flow.capacity(Area.of(5, 2)));
        assertEquals(List.of(Position.of(0, 0), Position.of(2, 0), Position.of(4, 0), Position.of(2, 1)),
                flow.layout(Area.of(5, 2), 4));
        assertEquals(List.of(Position.of(3, 0), Position.of(5, 0)),
                Flow.rows().gap(1).align(Flow.Alignment.END).layout(Area.of(6, 1), 2));
    }

    @Test
    void skippedCellsAreLeftOutAndColumnsFillTopToBottom() {
        Flow flow = Flow.columns().skip(Mask.of("01", "10"));

        assertEquals(List.of(Position.of(0, 1), Position.of(1, 0)), flow.layout(Area.of(2, 2), 5));
    }
}
