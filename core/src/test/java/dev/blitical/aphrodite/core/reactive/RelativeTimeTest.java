package dev.blitical.aphrodite.core.reactive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.reactive.time.RelativeTime;
import dev.blitical.aphrodite.reactive.time.RelativeTimeFormat;
import dev.blitical.aphrodite.reactive.time.RelativeTimeResolver;
import dev.blitical.aphrodite.reactive.time.RelativeUnit;
import dev.blitical.aphrodite.reactive.time.Scheduled;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class RelativeTimeTest {

    private static final @NotNull Instant START = Instant.parse("2026-01-01T12:00:00Z");

    private final ManualDomain domain = new ManualDomain();
    private final MutableClock clock = new MutableClock(START);
    private final ReactiveScope root = ReactiveScope.root(domain);

    RelativeTimeTest() {
        root.provide(Scope.CLOCK, clock);
    }

    @Test
    void pastRelativeTimeAdvancesAdaptivelyAcrossUnits() {
        Signal<String> ago = root.relativeTime(START);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(ago.get()));

        assertEquals(List.of("just now"), seen);
        assertEquals(1, domain.pendingTimers());

        advance(Duration.ofMillis(950));
        assertEquals(List.of("just now"), seen);

        advance(Duration.ofMillis(50));
        assertEquals("1 second ago", seen.getLast());

        advance(Duration.ofSeconds(58));
        assertEquals("59 seconds ago", seen.getLast());

        advance(Duration.ofSeconds(1));
        assertEquals("1 minute ago", seen.getLast());
        int countAtOneMinute = seen.size();

        // While in the minute bucket, advancing 30 seconds should not trigger updates.
        advance(Duration.ofSeconds(30));
        assertEquals(countAtOneMinute, seen.size());

        advance(Duration.ofSeconds(30));
        assertEquals("2 minutes ago", seen.getLast());
        assertEquals(countAtOneMinute + 1, seen.size());

        advance(Duration.ofMinutes(58));
        assertEquals("1 hour ago", seen.getLast());

        advance(Duration.ofHours(23));
        assertEquals("1 day ago", seen.getLast());
    }

    @Test
    void futureCountdownTicksDownSmoothlyAndCrossesIntoPast() {
        Instant target = START.plusSeconds(3);
        Signal<String> countdown = root.relativeTime(target);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(countdown.get()));

        assertEquals(List.of("in 3 seconds"), seen);

        advance(Duration.ofSeconds(1));
        assertEquals("in 2 seconds", seen.getLast());

        advance(Duration.ofSeconds(1));
        assertEquals("in 1 second", seen.getLast());

        advance(Duration.ofSeconds(1));
        assertEquals("just now", seen.getLast());

        advance(Duration.ofSeconds(1));
        assertEquals("1 second ago", seen.getLast());
    }

    @Test
    void futureCountdownNeverEmitsSixtySecondsAtMinuteBoundary() {
        Instant target = START.plusSeconds(61);
        Signal<String> countdown = root.relativeTime(target);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(countdown.get()));

        assertEquals("in 2 minutes", seen.getLast());

        advance(Duration.ofSeconds(1));
        assertEquals("in 1 minute", seen.getLast());

        advance(Duration.ofMillis(500));
        assertEquals("in 1 minute", seen.getLast());

        advance(Duration.ofMillis(500));
        assertEquals("in 59 seconds", seen.getLast());
    }

    @Test
    void clampedCountdownStopsSchedulingAtZero() {
        RelativeTimeFormat format = RelativeTimeFormat.longEnglish()
                .clampToNow(true)
                .justNowLabel("Expired");
        Signal<String> expires = root.relativeTime(START.plusSeconds(2), format);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(expires.get()));

        assertEquals(List.of("in 2 seconds"), seen);
        assertEquals(1, domain.pendingTimers());

        advance(Duration.ofSeconds(1));
        assertEquals("in 1 second", seen.getLast());

        advance(Duration.ofSeconds(1));
        assertEquals("Expired", seen.getLast());
        assertEquals(0, domain.pendingTimers());

        advance(Duration.ofSeconds(10));
        assertEquals(List.of("in 2 seconds", "in 1 second", "Expired"), seen);
        assertEquals(0, domain.pendingTimers());
    }

    @Test
    void cutoffSwitchesToStaticFallbackAndStopsSchedulingForPast() {
        RelativeTimeFormat format = RelativeTimeFormat.shortEnglish()
                .cutoff(Duration.ofMinutes(2), instant -> "static:" + instant.getEpochSecond());
        Signal<String> text = root.relativeTime(START, format);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(text.get()));

        assertEquals("now", seen.getLast());

        advance(Duration.ofMinutes(1));
        assertEquals("1m ago", seen.getLast());
        assertEquals(1, domain.pendingTimers());

        advance(Duration.ofMinutes(1));
        assertEquals("static:" + START.getEpochSecond(), seen.getLast());
        assertEquals(0, domain.pendingTimers());
    }

    @Test
    void customUnitsAndThresholdAndTemplatesWork() {
        RelativeTimeFormat format = RelativeTimeFormat.compact()
                .units(RelativeUnit.MINUTE, RelativeUnit.HOUR)
                .justNowThreshold(Duration.ofSeconds(30))
                .justNowLabel("<1m")
                .pastTemplate(unit -> unit + " old");

        Signal<String> age = root.relativeTime(START, format);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(age.get()));

        assertEquals("<1m", seen.getLast());

        advance(Duration.ofSeconds(45));
        assertEquals("<1m", seen.getLast());

        advance(Duration.ofSeconds(15));
        assertEquals("1m old", seen.getLast());
    }

    @Test
    void structuredAndCustomResolverSupportArbitraryTypes() {
        RelativeTimeResolver<String> compound = (now, target) -> {
            Duration remaining = Duration.between(now, target);
            if (remaining.isNegative() || remaining.isZero()) {
                return Scheduled.terminal("DONE");
            }
            long totalSeconds = (remaining.toMillis() + 999) / 1000;
            long minutes = totalSeconds / 60;
            long seconds = totalSeconds % 60;
            long remainderMillis = remaining.toMillis() % 1000;
            long nextMillis = remainderMillis == 0 ? 1000 : remainderMillis;
            return Scheduled.of(minutes + "m " + seconds + "s", Duration.ofMillis(nextMillis));
        };

        Signal<String> timer = root.relativeTime(START.plusSeconds(62), compound);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(timer.get()));

        assertEquals("1m 2s", seen.getLast());
        advance(Duration.ofSeconds(2));
        assertEquals("1m 0s", seen.getLast());
        advance(Duration.ofSeconds(60));
        assertEquals("DONE", seen.getLast());
        assertEquals(0, domain.pendingTimers());

        Signal<RelativeTime> structured = root.relativeTime(clock.instant().plusSeconds(5),
                RelativeTimeFormat.longEnglish().structured());
        assertEquals(new RelativeTime(5, RelativeUnit.SECOND, RelativeTime.Direction.FUTURE), structured.peek());
    }

    @Test
    void reactiveTargetImmediatelyReschedulesWhenChanged() {
        MutableSignal<Instant> target = root.signal(START.plusSeconds(10));
        Signal<String> text = root.relativeTime(target);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(text.get()));

        assertEquals(List.of("in 10 seconds"), seen);

        target.set(START.minusSeconds(120));
        domain.drain();
        assertEquals(List.of("in 10 seconds", "2 minutes ago"), seen);
        assertEquals(1, domain.pendingTimers());
    }

    @Test
    void clockContextInheritedByChildScopeAndOverridableExplicitly() {
        Scope child = root.child();
        Signal<String> fromContext = child.relativeTime(START.minusSeconds(5));
        assertEquals("5 seconds ago", fromContext.peek());

        Clock fixedLater = Clock.fixed(START.plusSeconds(120), ZoneOffset.UTC);
        Signal<String> explicit = child.relativeTime(START, RelativeTimeFormat.longEnglish(), fixedLater);
        assertEquals("2 minutes ago", explicit.peek());
    }

    @Test
    void closingScopeCancelsRelativeTimeTimers() {
        Scope child = root.child();
        Signal<String> ago = child.relativeTime(START);
        child.effect(ago::get);
        assertEquals(1, domain.pendingTimers());

        child.close();
        assertEquals(0, domain.pendingTimers());
    }

    @Test
    void pausedScopeSkipsRedrawsAndCatchesUpOnResume() {
        Signal<String> ago = root.relativeTime(START);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(ago.get()));
        assertEquals(List.of("just now"), seen);

        root.gate().pause();
        advance(Duration.ofSeconds(5));
        assertEquals(List.of("just now"), seen);

        root.gate().resume();
        domain.drain();
        assertEquals(List.of("just now", "5 seconds ago"), seen);
    }

    @Test
    void pollDeduplicatesByToStringByDefault() {
        record DisplayValue(int id, String label) {
            @Override
            public String toString() {
                return label;
            }
        }

        AtomicReference<DisplayValue> source = new AtomicReference<>(new DisplayValue(1, "100 coins"));
        Signal<DisplayValue> polled = root.poll(20, source::get);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(polled.get().id() + ":" + polled.get()));

        assertEquals(List.of("1:100 coins"), seen);

        // Different object instance (id=2), but identical toString() -> must NOT trigger the effect.
        source.set(new DisplayValue(2, "100 coins"));
        domain.advance(20);
        assertEquals(List.of("1:100 coins"), seen);

        // Different toString() -> triggers the effect.
        source.set(new DisplayValue(3, "150 coins"));
        domain.advance(20);
        assertEquals(List.of("1:100 coins", "3:150 coins"), seen);

        root.close();
        assertEquals(0, domain.pendingTimers());
    }

    @Test
    void pollCustomEqualityAndValidation() {
        AtomicInteger value = new AtomicInteger(10);
        Signal<Integer> coarse = root.poll(5, value::get, (a, b) -> (a / 10) == (b / 10));
        List<Integer> seen = new ArrayList<>();
        root.effect(() -> seen.add(coarse.get()));

        assertEquals(List.of(10), seen);

        value.set(14);
        domain.advance(5);
        assertEquals(List.of(10), seen);

        value.set(20);
        domain.advance(5);
        assertEquals(List.of(10, 20), seen);

        assertThrows(IllegalArgumentException.class, () -> root.poll(0, () -> "x"));
    }

    @Test
    void scheduledSignalTracksDependenciesAndHandlesTerminalAndClockJump() {
        MutableSignal<Boolean> active = root.signal(true);
        Signal<String> status = root.scheduled(() -> {
            if (!active.get()) {
                return Scheduled.terminal("STOPPED");
            }
            long seconds = Duration.between(START, clock.instant()).toSeconds();
            return Scheduled.of("t=" + seconds, Duration.ofSeconds(1));
        });

        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(status.get()));
        assertEquals(List.of("t=0"), seen);

        // Simulate TPS lag: wall clock jumps 4 seconds while only 20 ticks pass.
        clock.advance(Duration.ofSeconds(4));
        domain.advance(20);
        assertEquals(List.of("t=0", "t=4"), seen);

        // Switching dependency to terminal cancels the timer.
        active.set(false);
        domain.drain();
        assertEquals(List.of("t=0", "t=4", "STOPPED"), seen);
        assertEquals(0, domain.pendingTimers());

        // Switching back restarts scheduling.
        active.set(true);
        domain.drain();
        assertEquals("t=4", seen.getLast());
        assertEquals(1, domain.pendingTimers());
    }

    @Test
    void scheduledSignalClampsHugeDelaysWithoutOverflow() {
        Signal<String> far = root.scheduled(() -> Scheduled.of("far", Duration.ofDays(100_000_000)));
        assertEquals("far", far.peek());
        assertTrue(domain.pendingTimers() == 1);
    }

    @Test
    void sustainedLowTpsStillUpdatesCountdownOnTime() {
        // 130s countdown at 5 TPS (200 ms/tick) and 10 TPS (100 ms/tick): must still show seconds and reach Ready on
        // time instead of overshooting by minutes.
        for (long msPerTick : new long[] { 100L, 200L }) {
            ManualDomain lagDomain = new ManualDomain();
            MutableClock lagClock = new MutableClock(START);
            ReactiveScope lagRoot = ReactiveScope.root(lagDomain);
            lagRoot.provide(Scope.CLOCK, lagClock);

            RelativeTimeFormat format = RelativeTimeFormat.longEnglish()
                    .clampToNow(true)
                    .justNowLabel("Ready");
            Signal<String> countdown = lagRoot.relativeTime(START.plusSeconds(130), format);
            List<String> seen = new ArrayList<>();
            lagRoot.effect(() -> seen.add(countdown.get()));

            long totalTicks = (132_000L) / msPerTick;
            for (long step = 0; step < totalTicks; step++) {
                lagClock.advance(Duration.ofMillis(msPerTick));
                lagDomain.advance(1);
            }

            assertTrue(seen.contains("in 2 minutes"), "msPerTick=" + msPerTick + " seen=" + seen);
            assertTrue(seen.contains("in 1 minute"), "msPerTick=" + msPerTick + " seen=" + seen);
            assertTrue(seen.contains("in 5 seconds"), "msPerTick=" + msPerTick + " seen=" + seen);
            assertTrue(seen.contains("in 1 second"), "msPerTick=" + msPerTick + " seen=" + seen);
            assertEquals("Ready", seen.getLast());
            assertEquals(0, lagDomain.pendingTimers());
            lagRoot.close();
        }
    }

    @Test
    void extremeInstantsAndThresholdsDoNotOverflow() {
        RelativeTimeFormat hugeThreshold = RelativeTimeFormat.longEnglish()
                .justNowThreshold(Duration.ofSeconds(Long.MAX_VALUE / 2));

        assertEquals("just now", hugeThreshold.resolve(START, START.plusSeconds(10)).value());
        assertTrue(RelativeTimeFormat.longEnglish().resolve(START, Instant.MAX).value().endsWith("years"));
        assertTrue(RelativeTimeFormat.longEnglish().resolve(START, Instant.MIN).value().endsWith("ago"));
        assertThrows(IllegalArgumentException.class,
                () -> new RelativeTime(1, RelativeUnit.SECOND, RelativeTime.Direction.NOW));
    }

    @Test
    void scheduledEvaluatorRecoversAfterTransientException() {
        AtomicInteger attempts = new AtomicInteger();
        Signal<String> recovering = root.scheduled(() -> {
            int attempt = attempts.incrementAndGet();
            if (attempt == 1) {
                throw new IllegalStateException("transient failure");
            }
            return Scheduled.terminal("ok-" + attempt);
        });

        assertThrows(IllegalStateException.class, recovering::peek);
        assertEquals(1, domain.pendingTimers());

        advance(Duration.ofSeconds(1));
        assertEquals("ok-2", recovering.peek());
        assertEquals(0, domain.pendingTimers());
    }

    @Test
    void pollDetectsInPlaceMutationAndSurvivesThrowingSampler() {
        List<Integer> live = new ArrayList<>(List.of(1));
        Signal<List<Integer>> polled = root.poll(10, () -> live);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(polled.get().toString()));
        assertEquals(List.of("[1]"), seen);

        live.add(2);
        domain.advance(10);
        assertEquals(List.of("[1]", "[1, 2]"), seen);

        // Unobserved poll still samples on cadence.
        AtomicInteger unobservedCount = new AtomicInteger();
        Signal<Integer> unobserved = root.poll(10, unobservedCount::incrementAndGet);
        assertEquals(1, unobserved.peek());
        domain.advance(30);
        assertEquals(4, unobserved.peek());

        // Sampler reading a signal does not resample off-cadence.
        MutableSignal<Integer> other = root.signal(1);
        AtomicInteger samples = new AtomicInteger();
        Signal<Integer> untracked = root.poll(20, () -> {
            samples.incrementAndGet();
            return other.get();
        });
        assertEquals(1, untracked.peek());
        assertEquals(1, samples.get());
        other.set(2);
        domain.drain();
        assertEquals(1, samples.get());
        domain.advance(20);
        assertEquals(2, samples.get());
        assertEquals(2, untracked.peek());

        // Throwing sampler preserves last good value and reports error once per failure streak.
        AtomicInteger mode = new AtomicInteger(0);
        Signal<String> flaky = root.poll(5, () -> {
            if (mode.get() == 1) {
                throw new IllegalStateException("boom");
            }
            return "v" + mode.get();
        });
        assertEquals("v0", flaky.peek());
        int errorsBefore = domain.errors.size();
        mode.set(1);
        domain.advance(50);
        assertEquals("v0", flaky.peek());
        assertEquals(errorsBefore + 1, domain.errors.size());
        mode.set(2);
        domain.advance(5);
        assertEquals("v2", flaky.peek());
    }

    @Test
    void cutoffWithFutureTargetClampPrecedenceAndSpanningNow() {
        RelativeTimeFormat futureCutoff = RelativeTimeFormat.shortEnglish()
                .cutoff(Duration.ofSeconds(10), instant -> "far");
        Signal<String> future = root.relativeTime(START.plusSeconds(12), futureCutoff);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(future.get()));
        assertEquals(List.of("far"), seen);

        advance(Duration.ofSeconds(2));
        advance(Duration.ofMillis(50));
        assertEquals("in 10s", seen.getLast());

        // Clamp wins over cutoff for past targets.
        RelativeTimeFormat clampedCutoff = RelativeTimeFormat.longEnglish()
                .clampToNow(true)
                .justNowLabel("Expired")
                .cutoff(Duration.ofSeconds(5), instant -> "static");
        assertEquals("Expired", clampedCutoff.resolve(START.plusSeconds(60), START).value());
        assertTrue(clampedCutoff.resolve(START.plusSeconds(60), START).isTerminal());

        // Clamp does NOT become terminal before target is reached even with a large justNowThreshold.
        RelativeTimeFormat clampedThreshold = RelativeTimeFormat.longEnglish()
                .clampToNow(true)
                .justNowThreshold(Duration.ofSeconds(30))
                .justNowLabel("Ready");
        Scheduled<String> early = clampedThreshold.resolve(START, START.plusSeconds(20));
        assertEquals("Ready", early.value());
        assertEquals(Duration.ofSeconds(20), early.nextUpdateIn());

        // Future FLOOR + cutoff smaller than 1s does not overshoot target + cutoff.
        RelativeTimeFormat shortCutoff = RelativeTimeFormat.longEnglish()
                .futureRounding(RelativeTimeFormat.Rounding.FLOOR)
                .cutoff(Duration.ofMillis(500), instant -> "old");
        Scheduled<String> beforeTarget = shortCutoff.resolve(START.minusMillis(499), START);
        assertEquals("just now", beforeTarget.value());
        assertEquals(Duration.ofMillis(999), beforeTarget.nextUpdateIn());
    }

    @Test
    void resolvedValueNeverChangesBeforeNextUpdateIn() {
        List<RelativeTimeFormat> formats = List.of(
                RelativeTimeFormat.longEnglish(),
                RelativeTimeFormat.shortEnglish().pastRounding(RelativeTimeFormat.Rounding.CEIL),
                RelativeTimeFormat.compact().futureRounding(RelativeTimeFormat.Rounding.FLOOR),
                RelativeTimeFormat.longEnglish().clampToNow(true).justNowThreshold(Duration.ofSeconds(5)),
                RelativeTimeFormat.shortEnglish().cutoff(Duration.ofSeconds(10), i -> "static"),
                RelativeTimeFormat.longEnglish().units(RelativeUnit.MINUTE, RelativeUnit.HOUR));

        long[] offsetsMs = { -65_000, -10_500, -9_999, -1_500, -500, -1, 0, 1, 499, 1_000, 5_000, 10_000, 59_500,
                60_000, 61_000 };

        for (RelativeTimeFormat format : formats) {
            for (long offsetMs : offsetsMs) {
                Instant now = START.plusMillis(offsetMs);
                Scheduled<String> res = format.resolve(now, START);
                if (res.nextUpdateIn() == null) {
                    // Terminal must stay unchanged in the future.
                    assertEquals(res.value(), format.resolve(now.plusSeconds(10), START).value());
                } else {
                    long delayMs = res.nextUpdateIn().toMillis();
                    if (delayMs > 1) {
                        // Halfway through the sleep window, the value must still match.
                        Instant mid = now.plusMillis(delayMs / 2);
                        assertEquals(res.value(), format.resolve(mid, START).value(),
                                "Changed early for format=" + format + " offsetMs=" + offsetMs);
                    }
                }
            }
        }
    }

    @Test
    void creatingInsideRerunningEffectDoesNotLeakTimers() {
        MutableSignal<Integer> version = root.signal(0);
        root.effect(() -> {
            int v = version.get();
            Signal<String> rel = root.relativeTime(START.plusSeconds(10 + v));
            rel.peek();
        });
        assertEquals(1, domain.pendingTimers());

        version.set(1);
        domain.drain();
        assertEquals(1, domain.pendingTimers());

        version.set(2);
        domain.drain();
        assertEquals(1, domain.pendingTimers());

        root.close();
        assertEquals(0, domain.pendingTimers());
    }

    @Test
    void crossDomainTargetUpdatesRelativeTime() {
        ManualDomain otherDomain = new ManualDomain();
        ReactiveScope otherScope = ReactiveScope.root(otherDomain);
        MutableSignal<Instant> sharedTarget = otherScope.signal(START.plusSeconds(5));

        Signal<String> rel = root.relativeTime(sharedTarget);
        List<String> seen = new ArrayList<>();
        root.effect(() -> seen.add(rel.get()));

        otherDomain.drain();
        domain.drain();
        otherDomain.drain();
        domain.drain();
        assertEquals("in 5 seconds", seen.getLast());

        sharedTarget.set(START.minusSeconds(120));
        otherDomain.drain();
        domain.drain();
        assertEquals("2 minutes ago", seen.getLast());

        otherScope.close();
    }

    private void advance(@NotNull Duration duration) {
        long millis = duration.toMillis();
        long ticks = millis / 50L;
        long remainder = millis % 50L;
        for (long step = 0; step < ticks; step++) {
            clock.advance(Duration.ofMillis(50));
            domain.advance(1);
        }
        if (remainder > 0) {
            clock.advance(Duration.ofMillis(remainder));
            domain.drain();
        }
    }

    private static final class MutableClock extends Clock {

        private @NotNull Instant current;

        private MutableClock(@NotNull Instant initial) {
            this.current = initial;
        }

        void advance(@NotNull Duration delta) {
            current = current.plus(delta);
        }

        @Override
        public @NotNull ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public @NotNull Clock withZone(@NotNull ZoneId zone) {
            return this;
        }

        @Override
        public @NotNull Instant instant() {
            return current;
        }
    }
}
