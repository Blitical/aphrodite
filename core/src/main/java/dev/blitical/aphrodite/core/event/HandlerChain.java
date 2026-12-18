package dev.blitical.aphrodite.core.event;

import dev.blitical.aphrodite.event.Delivery;
import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.layout.Position;
import java.util.Arrays;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Event handlers in **subscription order**. Owning thread only.
///
/// Handlers may subscribe or unsubscribe while an event is being dispatched:
///
/// - **Dispatch allocates at most one [Delivery]**, and only once a handler accepts the event. It walks the array as
///   it was when the dispatch started.
/// - Removal leaves a hole that is compacted once the outermost dispatch ends, so indices never shift under a running
///   dispatch.
/// - Handlers added during a dispatch only see the next event.
public final class HandlerChain {

    private static final Subscription<?> @NotNull [] NONE = new Subscription<?>[0];

    private Subscription<?> @NotNull [] entries = NONE;
    private int size;
    private int dispatching;
    private boolean holes;

    /// @param channel the bridge channel the subscription listens through, or null; see [Subscription]
    public <E> @NotNull Subscription<E> add(@NotNull Class<E> type, @Nullable Object channel,
            @NotNull DeliveryHandler<? super E> handler) {
        Subscription<E> subscription = new Subscription<>(type, channel, handler);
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

    /// Offers the event to each handler in order, **stopping at the first one that consumes it**.
    ///
    /// @param cell the cell it hit, in the coordinates of this chain's owner, or null for the whole screen
    public @NotNull Propagation dispatch(@NotNull Dispatch dispatch, @Nullable Position cell) {
        int end = size;
        if (end == 0) {
            return Propagation.PASS;
        }

        dispatching++;
        try {
            Delivery delivery = null;
            for (int index = 0; index < end; index++) {
                Subscription<?> subscription = entries[index];
                if (subscription == null || !subscription.accepts(dispatch)) {
                    continue;
                }
                if (delivery == null) {
                    delivery = dispatch.at(cell);
                }
                if (subscription.offer(dispatch, delivery) == Propagation.CONSUME) {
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
