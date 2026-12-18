package dev.blitical.aphrodite.core.packet;

import java.util.ArrayDeque;
import java.util.Deque;
import org.jetbrains.annotations.NotNull;

/// The recent clicks of one player, **noting which were made on an outdated view**. Any thread.
///
/// - The network thread adds each click as it arrives. The server thread takes them as Paper fires their events, in
///   the same order.
/// - **A click is only matched when it is the oldest one left for the window.** Anything else, like a click Paper
///   dropped or turned into another kind, leaves the answer unknown, which counts as current. Clicks for other
///   windows and old ones are dropped first.
final class StaleClicks {

    private static final int REMEMBERED = 32;
    private static final long FORGET_AFTER_NANOS = 2_000_000_000L;

    private final @NotNull Deque<Entry> clicks = new ArrayDeque<>();

    synchronized void add(int containerId, int rawSlot, boolean stale) {
        if (clicks.size() == REMEMBERED) {
            clicks.removeFirst();
        }
        clicks.addLast(new Entry(containerId, rawSlot, stale, System.nanoTime()));
    }

    /// Takes the click on `rawSlot` of window `containerId`, if it is the oldest one left for that window.
    ///
    /// @return whether that click was made on an outdated view, or `false` if it can't be told
    synchronized boolean take(int containerId, int rawSlot) {
        long now = System.nanoTime();
        while (!clicks.isEmpty()) {
            Entry oldest = clicks.peekFirst();
            if (oldest.containerId() == containerId && now - oldest.at() < FORGET_AFTER_NANOS) {
                break;
            }
            clicks.removeFirst();
        }
        Entry oldest = clicks.peekFirst();
        if (oldest == null || oldest.rawSlot() != rawSlot) {
            return false;
        }
        clicks.removeFirst();
        return oldest.stale();
    }

    private record Entry(int containerId, int rawSlot, boolean stale, long at) {
    }
}
