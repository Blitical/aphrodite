package dev.blitical.aphrodite.core.event;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/// A screen's last-stop handlers, one per event type. Owning thread only.
///
/// - The **first registered type that matches** an event handles it, so register specific types before broad ones.
/// - Each fallback holds a lease on its own bridge channel, so bridged events reach it even when nothing else
///   listens. It only runs for deliveries on that channel, or delivered directly, so **an event bridged at several
///   priorities runs it once**, alongside the default priority's handlers.
public final class Fallbacks {

    private final @NotNull List<Fallback<?>> fallbacks = new ArrayList<>(2);

    /// A fallback that only runs for events delivered directly, like clicks.
    public <E> void set(@NotNull Class<E> type, @NotNull Consumer<? super E> fallback) {
        set(type, EventInterest.Lease.DIRECT, fallback);
    }

    /// Replaces the fallback of `type`, releasing the old one's lease.
    public <E> void set(@NotNull Class<E> type, @NotNull EventInterest.Lease lease,
            @NotNull Consumer<? super E> fallback) {
        Fallback<E> entry = new Fallback<>(type, lease, fallback);
        for (int index = 0; index < fallbacks.size(); index++) {
            Fallback<?> replaced = fallbacks.get(index);
            if (replaced.type == type) {
                fallbacks.set(index, entry);
                replaced.lease.release();
                return;
            }
        }
        fallbacks.add(entry);
    }

    /// Runs the fallback for `dispatch`'s event, if there is one for its channel.
    public void handle(@NotNull Dispatch dispatch) {
        Object event = dispatch.event();
        for (int index = 0; index < fallbacks.size(); index++) {
            Fallback<?> fallback = fallbacks.get(index);
            if (fallback.type.isInstance(event)) {
                fallback.accept(dispatch);
                return;
            }
        }
    }

    /// Releases every lease, once the screen is gone.
    public void releaseAll() {
        for (Fallback<?> fallback : fallbacks) {
            fallback.lease.release();
        }
        fallbacks.clear();
    }

    private static final class Fallback<E> {

        private final @NotNull Class<E> type;
        private final @NotNull EventInterest.Lease lease;
        private final @NotNull Consumer<? super E> handler;

        private Fallback(@NotNull Class<E> type, @NotNull EventInterest.Lease lease,
                @NotNull Consumer<? super E> handler) {
            this.type = Objects.requireNonNull(type, "type");
            this.lease = Objects.requireNonNull(lease, "lease");
            this.handler = Objects.requireNonNull(handler, "handler");
        }

        private void accept(@NotNull Dispatch dispatch) {
            Object channel = dispatch.channel();
            if (channel == null || channel == lease.channel()) {
                handler.accept(type.cast(dispatch.event()));
            }
        }
    }
}
