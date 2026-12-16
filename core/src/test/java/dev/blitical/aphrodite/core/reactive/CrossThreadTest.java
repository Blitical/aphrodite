package dev.blitical.aphrodite.core.reactive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.blitical.aphrodite.core.reactive.graph.SignalNode;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class CrossThreadTest {

    @Test
    void writesFromOtherThreadsAreQueuedOntoTheOwner() throws Exception {
        ManualDomain domain = new ManualDomain();
        Scope scope = ReactiveScope.root(domain);
        MutableSignal<Integer> counter = scope.signal(0);
        List<Integer> seen = new ArrayList<>();
        scope.effect(() -> seen.add(counter.get()));

        Thread worker = Thread.ofPlatform().start(() -> {
            counter.set(5);
            counter.update(current -> current + 1);
        });
        worker.join();

        assertEquals(0, counter.peek());
        domain.drain();
        assertEquals(6, counter.peek());
        assertEquals(List.of(0, 6), seen);
    }

    @Test
    void effectWaitsForAnUnevaluatedComputedOfAnotherDomain() {
        ManualDomain global = new ManualDomain();
        ManualDomain player = new ManualDomain();
        Scope globalScope = ReactiveScope.root(global);
        Scope playerScope = ReactiveScope.root(player);
        MutableSignal<Integer> online = globalScope.signal(1);
        Signal<String> summary = globalScope.computed(() -> online.get() + " online");
        List<String> seen = new ArrayList<>();
        playerScope.effect(() -> seen.add(summary.get() + " / " + online.get()));

        online.set(2);
        global.drain();
        player.drain();
        online.set(3);
        global.drain();
        player.drain();

        assertEquals(List.of("2 online / 2", "3 online / 3"), seen);
    }

    @Test
    void closingTheObservingScopeReleasesTheCrossDomainRelay() {
        ManualDomain global = new ManualDomain();
        ManualDomain player = new ManualDomain();
        MutableSignal<Integer> online = ReactiveScope.root(global).signal(1);
        Scope playerScope = ReactiveScope.root(player);
        playerScope.effect(online::get);
        global.drain();
        assertEquals(1, ((SignalNode<?>) online).observerCount());

        playerScope.close();
        global.drain();

        assertEquals(0, ((SignalNode<?>) online).observerCount());
    }

    @Test
    void mirrorAppliesEveryNewerSourceVersionRegardlessOfEquality() {
        ManualDomain global = new ManualDomain();
        ManualDomain player = new ManualDomain();
        MutableSignal<Integer> level = ReactiveScope.root(global)
                .signal(0, (old, next) -> Math.abs(old - next) <= 1);
        List<Integer> seen = new ArrayList<>();
        ReactiveScope.root(player).effect(() -> seen.add(level.get()));
        global.drain();

        level.set(3);
        level.set(1);
        global.drain();
        player.drain();

        assertEquals(List.of(0, 1), seen);
    }

    @Test
    void changesFromOneSourceFlushReachTheTargetTogether() {
        ManualDomain global = new ManualDomain();
        ManualDomain player = new ManualDomain();
        Scope globalScope = ReactiveScope.root(global);
        MutableSignal<Integer> width = globalScope.signal(1);
        MutableSignal<Integer> height = globalScope.signal(1);
        List<String> seen = new ArrayList<>();
        ReactiveScope.root(player).effect(() -> seen.add(width.get() + "x" + height.get()));
        global.drain();

        width.set(2);
        height.set(2);
        global.drain();
        while (player.queued() > 0) {
            player.runOne();
            player.flush();
        }

        assertEquals(List.of("1x1", "2x2"), seen);
    }

    @Test
    void nestedReaderClosingItselfDoesNotDetachTheOuterReadersMirror() {
        ManualDomain global = new ManualDomain();
        ManualDomain player = new ManualDomain();
        MutableSignal<Integer> online = ReactiveScope.root(global).signal(1);
        Scope playerScope = ReactiveScope.root(player);
        List<Integer> seen = new ArrayList<>();
        playerScope.effect(() -> {
            seen.add(online.get());
            Scope inner = playerScope.child();
            inner.effect(() -> {
                online.get();
                inner.close();
            });
        });
        global.drain();
        assertEquals(1, ((SignalNode<?>) online).observerCount());

        online.set(2);
        global.drain();
        player.drain();

        assertEquals(List.of(1, 2), seen);
    }

    @Test
    void relaysFollowRegistrationRetirementAndCloseAcrossOwnerThreads() throws Exception {
        try (ThreadedDomain source = new ThreadedDomain("source");
                ThreadedDomain target = new ThreadedDomain("target")) {
            Scope sourceScope = source.call(() -> ReactiveScope.root(source));
            SignalNode<Integer> online = (SignalNode<Integer>) source.call(() -> sourceScope.signal(1));
            List<Integer> seen = new CopyOnWriteArrayList<>();
            CountDownLatch updated = new CountDownLatch(1);
            Scope screen = target.call(() -> {
                Scope scope = ReactiveScope.root(target);
                scope.effect(() -> {
                    int count = online.get();
                    seen.add(count);
                    if (count == 2) {
                        updated.countDown();
                    }
                });
                return scope;
            });

            source.await(() -> online.observerCount() == 1);
            source.call(() -> {
                online.set(2);
                return null;
            });
            assertTrue(updated.await(2, TimeUnit.SECONDS));

            target.call(() -> {
                screen.close();
                return null;
            });
            source.await(() -> online.observerCount() == 0);

            Scope second = target.call(() -> {
                Scope scope = ReactiveScope.root(target);
                scope.effect(online::get);
                return scope;
            });
            source.await(() -> online.observerCount() == 1);
            source.call(() -> {
                source.retire();
                return null;
            });
            assertEquals(0, source.call(online::observerCount));

            target.call(() -> {
                second.close();
                return null;
            });
            assertTrue(target.call(second::isClosed));
            assertEquals(List.of(1, 2), seen);
            assertTrue(source.errors.isEmpty());
            assertTrue(target.errors.isEmpty());
        }
    }
}
