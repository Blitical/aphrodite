package dev.blitical.aphrodite.core.reactive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import dev.blitical.aphrodite.core.reactive.graph.SignalNode;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Resource;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class ScopeLifecycleTest {

    private final ManualDomain domain = new ManualDomain();
    private final Scope root = ReactiveScope.root(domain);

    @Test
    void cleanupsRunBeforeRerunAndInReverseOrderOnClose() {
        MutableSignal<Integer> counter = root.signal(0);
        List<String> log = new ArrayList<>();
        Scope scope = root.child();
        scope.effect(() -> {
            int seen = counter.get();
            log.add("run" + seen);
            scope.onCleanup(() -> log.add("cleanup" + seen));
        });
        scope.onCleanup(() -> log.add("first"));
        scope.onCleanup(() -> log.add("second"));

        counter.set(1);
        domain.drain();
        scope.close();
        scope.close();

        assertEquals(List.of("run0", "cleanup0", "run1", "second", "first", "cleanup1"), log);
    }

    @Test
    void pausedTreeHoldsEffectsBackAndRunsEachOnceOnResume() {
        ReactiveScope paused = ReactiveScope.root(domain);
        MutableSignal<Integer> counter = paused.signal(0);
        List<Integer> seen = new ArrayList<>();
        paused.child().effect(() -> seen.add(counter.get()));

        paused.gate().pause();
        counter.set(1);
        counter.set(2);
        domain.drain();
        assertEquals(List.of(0), seen);

        paused.gate().resume();
        domain.drain();
        assertEquals(List.of(0, 2), seen);
    }

    @Test
    void pausedTreeHoldsQueuedAndNewEffectsBack() {
        ReactiveScope paused = ReactiveScope.root(domain);
        MutableSignal<Integer> counter = paused.signal(0);
        List<String> seen = new ArrayList<>();
        paused.effect(() -> seen.add("queued " + counter.get()));
        counter.set(1);

        paused.gate().pause();
        paused.effect(() -> seen.add("created"));
        domain.drain();
        assertEquals(List.of("queued 0"), seen);

        paused.gate().resume();
        domain.drain();
        assertEquals(List.of("created", "queued 0", "queued 1"), seen.stream().sorted().toList());
    }

    @Test
    void closingScopeUnsubscribesFromLongLivedSignal() {
        MutableSignal<Integer> global = root.signal(0);
        Scope screen = root.child();
        Signal<Integer> doubled = screen.computed(() -> global.get() * 2);
        screen.effect(doubled::get);
        screen.effect(global::get);

        assertEquals(2, ((SignalNode<?>) global).observerCount());
        screen.close();

        assertEquals(0, ((SignalNode<?>) global).observerCount());
    }

    @Test
    void resourceResultArrivingAfterCloseIsDropped() {
        CompletableFuture<String> pending = new CompletableFuture<>();
        Scope scope = root.child();
        Signal<Resource<String>> resource = scope.resource(() -> pending);

        scope.close();
        pending.complete("late");
        domain.drain();

        assertInstanceOf(Resource.Loading.class, resource.peek());
    }

    @Test
    void resourceResultArrivingFromAnotherThreadIsWrittenOnOwner() throws Exception {
        CompletableFuture<String> pending = new CompletableFuture<>();
        Signal<Resource<String>> resource = root.resource(() -> pending);

        Thread worker = Thread.ofPlatform().start(() -> pending.complete("loaded"));
        worker.join();
        assertInstanceOf(Resource.Loading.class, resource.peek());
        domain.drain();

        assertEquals(new Resource.Ready<>("loaded"), resource.peek());
    }
}
