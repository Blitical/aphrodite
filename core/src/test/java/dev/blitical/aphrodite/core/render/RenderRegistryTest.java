package dev.blitical.aphrodite.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class RenderRegistryTest {

    private final AtomicLong clock = new AtomicLong();
    private final RenderRegistry registry = new RenderRegistry(2, clock::get, 20);

    @Test
    void idsChangeOnlyWhenContentChanges() {
        long first = registry.commit(0, "sword", true, null);

        assertEquals(RenderRegistry.UNCHANGED, registry.commit(0, "sword", true, null));
        long second = registry.commit(0, "golden sword", true, null);
        long air = registry.commit(0, "air", false, null);

        assertNotEquals(first, second);
        assertEquals(RenderRegistry.NO_ID, air);
        assertTrue(Objects.requireNonNull(registry.find(first)).isRetired());
        assertTrue(Objects.requireNonNull(registry.find(second)).isRetired());
    }

    @Test
    void retiredIdsAreStaleUntilTheWindowEnds() {
        long old = registry.commit(1, "price: 10", true, null);
        clock.set(5);
        long current = registry.commit(1, "price: 20", true, null);

        RenderRecord live = Objects.requireNonNull(registry.find(current));
        assertFalse(live.isRetired());
        assertEquals(1, live.slot());
        assertTrue(Objects.requireNonNull(registry.find(old)).isRetired());

        clock.set(26);
        assertNull(registry.find(old));
    }
}
