package dev.blitical.aphrodite.core.canvas;

import static dev.blitical.aphrodite.core.canvas.TestCanvas.PASS;
import static dev.blitical.aphrodite.core.canvas.TestCanvas.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.Modifier;
import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.event.TargetedEvent;
import dev.blitical.aphrodite.event.ViewerEvent;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class EventRoutingTest {

    private final TestCanvas test = new TestCanvas(1, 1);
    private final List<String> log = new ArrayList<>();
    private final Poke poke = new Poke(TestCanvas.viewer(), Target.slot(0));

    @Test
    void outermostModifierFirstThenLowerLayersThenCanvasThenFallback() {
        test.canvas().set(0, 0, logging("bottom", text("bottom"), Propagation.PASS), 0);
        test.canvas().set(0, 0, logging("inner", text("top"), Propagation.PASS)
                .with(Modifier.on(Poke.class, record("a", Propagation.PASS)))
                .with(Modifier.on(Poke.class, record("b", Propagation.PASS))), 1);
        test.canvas().on(Poke.class, record("canvas", Propagation.PASS));
        test.session.fallbacks().set(Poke.class, event -> log.add("fallback"));

        assertFalse(test.deliver(poke, 0));
        assertEquals(List.of("b", "a", "inner", "bottom", "canvas", "fallback"), log);
    }

    @Test
    void consumingStopsTheEventAndSkipsTheFallback() {
        test.canvas().set(0, 0, logging("bottom", text("bottom"), Propagation.PASS), 0);
        test.canvas().set(0, 0, logging("inner", text("top"), Propagation.CONSUME)
                .with(Modifier.on(Poke.class, record("outer", Propagation.PASS))), 1);
        test.session.fallbacks().set(Poke.class, event -> log.add("fallback"));

        assertTrue(test.deliver(poke, 0));
        assertEquals(List.of("outer", "inner"), log);
    }

    @Test
    void passingElementIsSkippedAndUnhandledEventsWithoutFallbackAreDropped() {
        test.canvas().set(0, 0, logging("hidden", text(PASS), Propagation.CONSUME), 1);

        assertFalse(test.deliver(poke, 0));
        assertEquals(List.of(), log);
    }

    @Test
    void untargetedEventsReachEverySubscriberInOrder() {
        test.canvas().set(0, 0, context -> {
            context.on(Nudge.class, record("element", Propagation.PASS));
            return Signal.constant("top");
        });
        test.canvas().on(ViewerEvent.class, record("canvas", Propagation.PASS));
        test.session.fallbacks().set(Nudge.class, event -> log.add("fallback"));

        test.deliver(new Nudge(TestCanvas.viewer()), -1);

        assertEquals(List.of("element", "canvas", "fallback"), log);
    }

    @Test
    void bridgedEventsReachOnlyTheirChannelAndLeasesEndWithTheElement() {
        Object normal = new Object();
        Object high = new Object();
        List<Object> released = new ArrayList<>();
        TestCanvas bridged = new TestCanvas(1, 1, (type, options) -> {
            Object channel = options.priority() == EventPriority.HIGH ? high : normal;
            return new EventInterest.Lease() {
                @Override
                public @Nullable Object channel() {
                    return channel;
                }

                @Override
                public void release() {
                    released.add(channel);
                }
            };
        });
        LayerHandle element = bridged.canvas().set(0, 0, context -> {
            context.on(Nudge.class, record("normal", Propagation.PASS));
            context.on(Nudge.class, ListenOptions.at(EventPriority.HIGH), record("high", Propagation.PASS));
            return Signal.constant("top");
        });
        Player viewer = TestCanvas.viewer();
        Nudge nudge = new Nudge(viewer);

        bridged.session.broadcast(new Dispatch(nudge, high, viewer, null, true, null));
        assertEquals(List.of("high"), log, "a bridged event only reaches its own channel");

        bridged.deliver(nudge, -1);
        assertEquals(List.of("high", "normal", "high"), log, "a published event reaches every listener");

        element.remove();
        assertEquals(2, released.size());
    }

    private @NotNull Element<String> logging(@NotNull String name, @NotNull Element<String> element,
            @NotNull Propagation result) {
        return context -> {
            context.on(Poke.class, record(name, result));
            return element.render(context);
        };
    }

    private <E> @NotNull EventHandler<E> record(@NotNull String name,
            @NotNull Propagation result) {
        return event -> {
            log.add(name);
            return result;
        };
    }

    private record Poke(@NotNull Player viewer, @NotNull Target target) implements TargetedEvent {
    }

    private record Nudge(@NotNull Player viewer) implements ViewerEvent {
    }
}
