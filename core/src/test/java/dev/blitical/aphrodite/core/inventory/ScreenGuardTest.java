package dev.blitical.aphrodite.core.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class ScreenGuardTest {

    private final ScreenGuard<String> guard = new ScreenGuard<>();
    private final AtomicInteger unregistered = new AtomicInteger();
    private final List<String> failures = new ArrayList<>();

    @Test
    void screensThatFailOrDeferClosingStayDeniedUntilReallyClosed() {
        guard.track("failing");
        guard.track("deferred");
        guard.track("closing");

        guard.shutdown(screen -> {
            switch (screen) {
                case "failing" -> throw new IllegalStateException("not the owning region");
                case "closing" -> guard.release(screen);
                default -> {
                    // Closes later, on the viewer's own scheduler.
                }
            }
        }, (screen, exception) -> failures.add(screen), unregistered::incrementAndGet);

        guard.scopeEnded("failing");
        guard.scopeEnded("deferred");
        assertEquals(List.of("failing"), failures);
        assertTrue(guard.denies("failing"));
        assertTrue(guard.denies("deferred"));
        assertFalse(guard.denies("closing"));
        assertEquals(0, unregistered.get());

        guard.release("deferred");
        assertEquals(0, unregistered.get());
        guard.release("failing");
        guard.release("failing");
        assertEquals(1, unregistered.get());
        assertThrows(IllegalStateException.class, () -> guard.track("late"));
    }

    @Test
    void whileRunningAScopeEndingReleasesAndNothingIsDenied() {
        guard.track("screen");
        assertFalse(guard.denies("screen"));

        guard.scopeEnded("screen");
        guard.shutdown(screen -> failures.add(screen), (screen, exception) -> failures.add(screen),
                unregistered::incrementAndGet);

        assertEquals(List.of(), failures);
        assertEquals(1, unregistered.get());
    }
}
