package dev.blitical.aphrodite.core.packet;

import dev.blitical.aphrodite.core.AphroditeBuildConstants;
import dev.blitical.aphrodite.core.platform.PacketEventsProbe;
import dev.blitical.aphrodite.core.platform.PacketEventsState;
import java.util.Objects;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The gate to everything that needs PacketEvents. **Any thread.**
///
/// The hooks start right away when PacketEvents is ready at startup, so they see the recipes sent to joining
/// players. Otherwise they start the first time a feature needs them.
public final class PacketFeatures implements AutoCloseable {

    private final @NotNull Plugin host;
    private final @NotNull PacketEventsProbe probe;
    private @Nullable PacketEventsHooks hooks;
    private boolean closed;

    public PacketFeatures(@NotNull Plugin host, @NotNull PacketEventsProbe probe) {
        this.host = Objects.requireNonNull(host, "host");
        this.probe = Objects.requireNonNull(probe, "probe");
        if (probe.state().isUsable()) {
            hooks = new PacketEventsHooks(host);
        }
    }

    public @NotNull PacketEventsProbe probe() {
        return probe;
    }

    /// The packet hooks, started if needed.
    ///
    /// @throws IllegalStateException if PacketEvents is missing, disabled or too old, after logging it as severe
    public synchronized @NotNull PacketHooks require() {
        PacketEventsState state = probe.state();
        if (!state.isUsable() || closed) {
            IllegalStateException missing = new IllegalStateException("This feature needs PacketEvents v"
                    + AphroditeBuildConstants.PACKETEVENTS_VERSION + " or newer, but PacketEvents is: "
                    + (closed ? "Shut Down" : state.describe()));
            host.getLogger().log(Level.SEVERE, missing.getMessage(), missing);
            throw missing;
        }

        PacketEventsHooks started = hooks;
        if (started == null) {
            started = new PacketEventsHooks(host);
            hooks = started;
        }
        return started;
    }

    @Override
    public synchronized void close() {
        closed = true;
        PacketEventsHooks started = hooks;
        hooks = null;
        if (started != null) {
            started.close();
        }
    }
}
