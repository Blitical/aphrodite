package dev.blitical.aphrodite.core.inventory.window;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.jetbrains.annotations.NotNull;

/// Hands out map ids **no real map uses**, and reuses each player's freed ones. Any thread.
///
/// - Ids count down from the largest int. Real maps count up from 0, so they never meet.
/// - A client keeps every map it was shown until it leaves, so reusing ids keeps that memory bounded.
public final class MapIds {

    private static final @NotNull AtomicInteger NEXT = new AtomicInteger(Integer.MAX_VALUE);

    private final @NotNull Map<UUID, Deque<Integer>> freed = new ConcurrentHashMap<>();

    public int reserve(@NotNull UUID player) {
        Deque<Integer> free = freed.get(player);
        if (free != null) {
            synchronized (free) {
                Integer reused = free.pollFirst();
                if (reused != null) {
                    return reused;
                }
            }
        }
        return NEXT.getAndDecrement();
    }

    public void release(@NotNull UUID player, int mapId) {
        Deque<Integer> free = freed.computeIfAbsent(player, ignored -> new ArrayDeque<>());
        synchronized (free) {
            free.addFirst(mapId);
        }
    }

    /// Forgets `player`'s freed ids, since a new connection starts without any maps.
    public void forget(@NotNull UUID player) {
        freed.remove(player);
    }
}
