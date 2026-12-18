package dev.blitical.aphrodite.core.packet;

import dev.blitical.aphrodite.core.AphroditeBuildConstants;
import dev.blitical.aphrodite.core.platform.PacketEventsProbe;
import java.util.Objects;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The gate to everything that needs PacketEvents. **Any thread.**
///
/// - The hooks start right away when PacketEvents is ready at startup, so they see the recipes sent to joining
///   players. Otherwise they start the first time a feature needs them.
/// - **A reloaded PacketEvents gets new hooks**, since the old ones were registered with the old instance.
public final class PacketFeatures implements AutoCloseable {

    private final @NotNull Plugin host;
    private final @NotNull PacketEventsProbe probe;
    private @Nullable PacketEventsHooks hooks;
    private @Nullable Plugin hooked;
    private boolean closed;

    public PacketFeatures(@NotNull Plugin host, @NotNull PacketEventsProbe probe) {
        this.host = Objects.requireNonNull(host, "host");
        this.probe = Objects.requireNonNull(probe, "probe");
        Plugin packetEvents = probe.usablePlugin();
        if (packetEvents != null) {
            hooks = new PacketEventsHooks(host);
            hooked = packetEvents;
        }
    }

    public @NotNull PacketEventsProbe probe() {
        return probe;
    }

    /// The packet hooks, started if needed.
    ///
    /// @throws IllegalStateException if PacketEvents is missing, disabled or too old, after logging it as severe
    public synchronized @NotNull PacketHooks require() {
        Plugin packetEvents = closed ? null : probe.usablePlugin();
        if (packetEvents == null) {
            IllegalStateException missing = new IllegalStateException("This feature needs PacketEvents v"
                    + AphroditeBuildConstants.PACKETEVENTS_VERSION + " or newer, but PacketEvents is: "
                    + (closed ? "Shut Down" : probe.state().describe()));
            host.getLogger().log(Level.SEVERE, missing.getMessage(), missing);
            throw missing;
        }

        PacketEventsHooks started = hooks;
        if (started != null && hooked != packetEvents) {
            stop(started);
            started = null;
        }
        if (started == null) {
            started = new PacketEventsHooks(host);
            hooks = started;
            hooked = packetEvents;
        }
        return started;
    }

    /// The packet hooks if PacketEvents is usable right now, started if needed, or null. **Never logs**, so screens
    /// can use it to work better when PacketEvents happens to be there.
    public synchronized @Nullable PacketHooks optional() {
        if (closed || probe.usablePlugin() == null) {
            return null;
        }
        return require();
    }

    @Override
    public synchronized void close() {
        closed = true;
        PacketEventsHooks started = hooks;
        hooks = null;
        hooked = null;
        if (started != null) {
            stop(started);
        }
    }

    /// The old PacketEvents may already be gone, which must not stop Aphrodite from moving on.
    private void stop(@NotNull PacketEventsHooks started) {
        try {
            started.close();
        } catch (RuntimeException exception) {
            host.getLogger().log(Level.FINE, "Could not unregister from an old PacketEvents", exception);
        }
    }
}
