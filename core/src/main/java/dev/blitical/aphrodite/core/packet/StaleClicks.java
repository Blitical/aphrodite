package dev.blitical.aphrodite.core.packet;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import org.jetbrains.annotations.NotNull;

/// The recent clicks of one player, **noting which were made on an outdated view**. Any thread.
///
/// - The network thread adds each click as it arrives. The server thread takes them as Paper fires their events, in
///   the same order.
/// - Some click packets fire no event, like the steps of a drag, so taking a click also drops the older ones.
final class StaleClicks {

    private static final int REMEMBERED = 32;

    private final @NotNull Deque<Entry> clicks = new ArrayDeque<>();

    synchronized void add(int rawSlot, boolean stale) {
        if (clicks.size() == REMEMBERED) {
            clicks.removeFirst();
        }
        clicks.addLast(new Entry(rawSlot, stale));
    }

    /// Takes the oldest click on `rawSlot`, and every click before it.
    ///
    /// @return whether that click was made on an outdated view, or `false` if none is known
    synchronized boolean take(int rawSlot) {
        int skipped = 0;
        for (Iterator<Entry> iterator = clicks.iterator(); iterator.hasNext(); skipped++) {
            Entry entry = iterator.next();
            if (entry.rawSlot() == rawSlot) {
                for (int dropped = 0; dropped <= skipped; dropped++) {
                    clicks.removeFirst();
                }
                return entry.stale();
            }
        }
        return false;
    }

    private record Entry(int rawSlot, boolean stale) {
    }
}
