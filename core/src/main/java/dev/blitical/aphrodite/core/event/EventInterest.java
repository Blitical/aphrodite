package dev.blitical.aphrodite.core.event;

import dev.blitical.aphrodite.event.ListenOptions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Learns which events screens listen to, so bridges only subscribe to what is used.
///
/// **Any thread.**
@FunctionalInterface
public interface EventInterest {

    /// Interest that bridges nothing: every subscription gets events delivered directly only.
    @NotNull EventInterest NONE = (type, options) -> Lease.DIRECT;

    /// Starts listening to `type`. Release the lease when the subscription ends.
    ///
    /// @throws IllegalStateException if several bridges handle `type`
    @NotNull Lease listen(@NotNull Class<?> type, @NotNull ListenOptions options);

    /// One subscription's hold on a bridge channel.
    interface Lease {

        /// A lease on no channel, for events nothing bridges.
        @NotNull Lease DIRECT = new Lease() {
            @Override
            public @Nullable Object channel() {
                return null;
            }

            @Override
            public void release() {
            }
        };

        /// The channel events of this subscription arrive through, or null if nothing bridges them.
        @Nullable Object channel();

        /// Ends the hold. Releasing twice does nothing.
        void release();
    }
}
