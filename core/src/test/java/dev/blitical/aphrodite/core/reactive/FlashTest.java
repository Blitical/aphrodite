package dev.blitical.aphrodite.core.reactive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.reactive.time.Flash;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class FlashTest {

    private final ManualDomain domain = new ManualDomain();
    private final Scope scope = ReactiveScope.root(domain);

    @Test
    void showingAgainRestartsTheCountdown() {
        Flash<String> error = scope.flash(60);
        error.show("Not enough coins");

        domain.advance(59);
        assertEquals(Optional.of("Not enough coins"), error.peek());

        error.show("Still not enough");
        domain.advance(59);
        assertEquals(Optional.of("Still not enough"), error.peek());

        domain.advance(1);
        assertEquals(Optional.empty(), error.peek());
    }

    @Test
    void closingTheScopeCancelsCountdownsAndIntervals() {
        Flash<String> error = scope.flash(60);
        AtomicInteger ticks = new AtomicInteger();
        scope.interval(10, ticks::incrementAndGet);
        error.show("Not enough coins");

        domain.advance(25);
        scope.close();
        domain.advance(100);

        assertEquals(2, ticks.get());
        assertEquals(0, domain.pendingTimers());
    }

    @Test
    void astableBlinksTheGivenNumberOfTimesThenStops() {
        Flash<String> warning = scope.flash(Flash.astable(2, 3).times(2));
        warning.show("Low balance");
        assertEquals(Optional.of("Low balance"), warning.peek());

        domain.advance(2);
        assertEquals(Optional.empty(), warning.peek());
        assertTrue(warning.isRunning());

        domain.advance(3);
        assertEquals(Optional.of("Low balance"), warning.peek());

        domain.advance(2);
        assertEquals(Optional.empty(), warning.peek());
        assertFalse(warning.isRunning());
        assertEquals(0, domain.pendingTimers());
    }

    @Test
    void stoppingClearsRightAwayAndRetriggerOffIgnoresShowsWhileRunning() {
        Flash<String> blinking = scope.flash(Flash.astable(5, 5));
        blinking.show("on");
        blinking.stop();
        assertEquals(Optional.empty(), blinking.peek());
        assertEquals(0, domain.pendingTimers());

        Flash<String> first = scope.flash(Flash.monostable(5).retrigger(false));
        first.show("first");
        first.show("second");
        assertEquals(Optional.of("first"), first.peek());
    }

    @Test
    void finishingStartsTheNextStepWhichCountsDown() {
        Flash<String> waiting = scope.flash(3);
        Flash<String> armed = scope.flash(10);
        Signal<Long> waitLeft = waiting.remaining();
        Signal<Long> armedLeft = armed.remaining();
        waiting.onFinish(() -> armed.show("Click to confirm"));

        waiting.show("Please wait");
        assertEquals(3L, waitLeft.peek());
        domain.advance(2);
        assertEquals(1L, waitLeft.peek());

        domain.advance(1);
        assertEquals(0L, waitLeft.peek());
        assertEquals(Optional.of("Click to confirm"), armed.peek());
        assertEquals(10L, armedLeft.peek());

        armed.stop();
        assertEquals(0L, armedLeft.peek());
        assertEquals(0, domain.pendingTimers());
    }
}
