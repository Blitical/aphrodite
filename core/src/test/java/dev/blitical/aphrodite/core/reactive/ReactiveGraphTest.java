package dev.blitical.aphrodite.core.reactive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.blitical.aphrodite.core.reactive.graph.SignalNode;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class ReactiveGraphTest {

    private final ManualDomain domain = new ManualDomain();
    private final Scope scope = ReactiveScope.root(domain);

    @Test
    void diamondRunsEffectOncePerChangeWithConsistentValues() {
        MutableSignal<Integer> source = scope.signal(1);
        Signal<Integer> doubled = scope.computed(() -> source.get() * 2);
        Signal<Integer> incremented = scope.computed(() -> source.get() + 1);
        List<String> seen = new ArrayList<>();
        scope.effect(() -> seen.add(doubled.get() + "/" + incremented.get()));

        source.set(5);
        domain.drain();
        source.set(7);
        domain.drain();

        assertEquals(List.of("2/2", "10/6", "14/8"), seen);
    }

    @Test
    void equalRecomputationDoesNotNotifyDownstream() {
        MutableSignal<Integer> number = scope.signal(1);
        AtomicInteger labelRuns = new AtomicInteger();
        Signal<Boolean> odd = scope.computed(() -> number.get() % 2 != 0);
        Signal<String> label = scope.computed(() -> {
            labelRuns.incrementAndGet();
            return odd.get() ? "odd" : "even";
        });
        AtomicInteger effectRuns = new AtomicInteger();
        scope.effect(() -> {
            label.get();
            effectRuns.incrementAndGet();
        });

        number.set(3);
        domain.drain();
        number.set(5);
        domain.drain();

        assertEquals(1, labelRuns.get());
        assertEquals(1, effectRuns.get());
    }

    @Test
    void branchSwitchUnsubscribesFromSignalsNoLongerRead() {
        MutableSignal<Boolean> useLeft = scope.signal(true);
        MutableSignal<String> left = scope.signal("left");
        MutableSignal<String> right = scope.signal("right");
        List<String> seen = new ArrayList<>();
        scope.effect(() -> seen.add(useLeft.get() ? left.get() : right.get()));

        useLeft.set(false);
        domain.drain();
        left.set("ignored");
        domain.drain();
        right.set("right2");
        domain.drain();

        assertEquals(List.of("left", "right", "right2"), seen);
        assertEquals(0, ((SignalNode<?>) left).observerCount());
    }

    @Test
    void manySetsSchedulesOneFlushAndOneEffectRun() {
        MutableSignal<Integer> counter = scope.signal(0);
        AtomicInteger runs = new AtomicInteger();
        scope.effect(() -> {
            counter.get();
            runs.incrementAndGet();
        });

        for (int index = 1; index <= 100; index++) {
            counter.set(index);
        }

        assertEquals(1, runs.get());
        assertEquals(1, domain.queued());
        domain.drain();
        assertEquals(2, runs.get());
    }

    @Test
    void selfFeedingEffectHitsTheFlushRoundCap() {
        MutableSignal<Integer> counter = scope.signal(0);
        scope.effect(() -> counter.set(counter.get() + 1));

        IllegalStateException failure = assertThrows(IllegalStateException.class, domain::flush);

        assertTrue(failure.getMessage().contains("did not settle"));
        assertTrue(counter.peek() <= 102);
    }

    @Test
    void computedReadingItselfFailsInsteadOfLooping() {
        AtomicInteger reads = new AtomicInteger();
        List<Signal<Integer>> self = new ArrayList<>();
        Signal<Integer> recursive = scope.computed(() -> reads.incrementAndGet() + self.getFirst().get());
        self.add(recursive);

        assertThrows(IllegalStateException.class, recursive::peek);
        assertEquals(1, reads.get());
    }

    @Test
    void cycleClosedThroughAPreviouslyValidDependencyIsDetected() {
        MutableSignal<Boolean> flag = scope.signal(false);
        List<Signal<Integer>> later = new ArrayList<>();
        Signal<Integer> a = scope.computed(() -> flag.get() ? later.getFirst().get() + 1 : 1);
        Signal<Integer> b = scope.computed(() -> a.get() * 2);
        later.add(b);
        assertEquals(1, a.peek());
        assertEquals(2, b.peek());

        flag.set(true);

        IllegalStateException failure = assertThrows(IllegalStateException.class, a::peek);
        assertTrue(failure.getMessage().contains("Cycle"));
        assertThrows(IllegalStateException.class, b::peek);

        flag.set(false);
        assertEquals(1, a.peek());
        assertEquals(2, b.peek());
    }

    @Test
    void flushCapDisposesRunawayEffectsAndKeepsTheGraphConsistent() {
        MutableSignal<Integer> x = scope.signal(0);
        Signal<Integer> derived = scope.computed(x::get);
        scope.effect(() -> {
            derived.get();
            x.set(x.peek() + 1);
        });
        assertThrows(IllegalStateException.class, domain::flush);

        int settled = x.peek();
        List<Integer> direct = new ArrayList<>();
        List<Integer> throughComputed = new ArrayList<>();
        scope.effect(() -> direct.add(x.get()));
        scope.effect(() -> throughComputed.add(derived.get()));
        x.set(-1);
        domain.drain();

        assertEquals(List.of(settled, -1), direct);
        assertEquals(List.of(settled, -1), throughComputed);
        assertEquals(-1, x.peek());
    }

    @Test
    void effectsQueuedByCleanupsAtTheFlushCapStillRun() {
        MutableSignal<Integer> x = scope.signal(0);
        MutableSignal<Integer> healthy = scope.signal(0);
        List<Integer> seen = new ArrayList<>();
        scope.effect(() -> seen.add(healthy.get()));
        AtomicInteger runs = new AtomicInteger();
        scope.effect(() -> {
            // Only the last run before the cap (creation plus 100 rounds) registers the cleanup, so the healthy
            // effect stays clean until the runaway effect is disposed.
            if (runs.incrementAndGet() > 100) {
                scope.onCleanup(() -> healthy.set(1));
            }
            x.set(x.get() + 1);
        });

        domain.drain();

        assertEquals(1, domain.errors.size());
        assertEquals(List.of(0, 1), seen);
    }
}
