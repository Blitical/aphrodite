package dev.blitical.aphrodite.core.canvas;

import static dev.blitical.aphrodite.core.canvas.TestCanvas.PASS;
import static dev.blitical.aphrodite.core.canvas.TestCanvas.text;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.pane.Pages;
import dev.blitical.aphrodite.reactive.MutableSignal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class PagesTest {

    @Test
    void onlyTheShownPageExistsAndSwitchingClosesTheOldOne() {
        TestCanvas test = new TestCanvas(1, 1);
        MutableSignal<Integer> page = test.scope.signal(0);
        List<String> log = new ArrayList<>();
        Pages<String> pages = Pages.<String>of(page)
                .pageFrom(context -> {
                    log.add("open 0");
                    context.onCleanup(() -> log.add("close 0"));
                    return Pane.filled(text("zero"));
                })
                .pageFrom(context -> {
                    log.add("open 1");
                    context.onCleanup(() -> log.add("close 1"));
                    return Pane.filled(text("one"));
                });
        test.canvas().pane(pages);
        test.watch();

        assertEquals(List.of("zero"), test.shown());
        assertEquals(List.of("open 0"), log);

        page.set(1);
        assertEquals(List.of("one"), test.shown());
        assertEquals(List.of("open 0", "close 0", "open 1"), log);

        page.set(5);
        assertEquals(List.of(PASS), test.shown());
        assertEquals(List.of("open 0", "close 0", "open 1", "close 1"), log);
    }
}
