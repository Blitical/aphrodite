package dev.blitical.aphrodite.core.event;

import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.Propagation;
import java.util.Arrays;
import org.jetbrains.annotations.NotNull;

/// Event handlers in **subscription order**. Owning thread only.
///
/// Handlers may subscribe or unsubscribe while an event is being dispatched:
///
/// - **Dispatch allocates nothing.** It walks the array as it was when the dispatch started.
/// - Removal leaves a hole that is compacted once the outermost dispatch ends, so indices never shift under a running
///   dispatch.
/// - Handlers added during a dispatch only see the next event.
public final class HandlerChain {

    private static final Subscription<?> @NotNull [] NONE = new Subscription<?>[0];

    private Subscription<?> @NotNull [] entries = NONE;
    private int size;
    private int dispatching;
    private boolean holes;

    public <E> @NotNull Subscription<E> add(@NotNull Class<E> type, @NotNull EventHandler<? super E> handler) {
        Subscription<E> subscription = new Subscription<>(type, handler);
        if (size == entries.length) {
            entries = Arrays.copyOf(entries, Math.max(4, size * 2));
        }
        entries[size++] = subscription;
        return subscription;
    }

    public void remove(@NotNull Subscription<?> subscription) {
        for (int index = 0; index < size; index++) {
            if (entries[index] == subscription) {
                entries[index] = null;
                holes = true;
                break;
            }
        }
        if (dispatching == 0) {
            compact();
        }
    }

    public boolean isEmpty() {
        return size == 0;
    }

    /// Offers `event` to each handler in order, **stopping at the first one that consumes it**.
    public @NotNull Propagation dispatch(@NotNull Object event) {
        int end = size;
        if (end == 0) {
            return Propagation.PASS;
        }

        dispatching++;
        try {
            for (int index = 0; index < end; index++) {
                Subscription<?> subscription = entries[index];
                if (subscription != null && subscription.offer(event) == Propagation.CONSUME) {
                    return Propagation.CONSUME;
                }
            }
            return Propagation.PASS;
        } finally {
            if (--dispatching == 0) {
                compact();
            }
        }
    }

    private void compact() {
        if (!holes) {
            return;
        }
        holes = false;
        int kept = 0;
        for (int index = 0; index < size; index++) {
            Subscription<?> subscription = entries[index];
            if (subscription != null) {
                entries[kept++] = subscription;
            }
        }
        Arrays.fill(entries, kept, size, null);
        size = kept;
    }
}
