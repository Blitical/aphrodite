package dev.blitical.aphrodite.core;

import dev.blitical.aphrodite.Aphrodite;
import dev.blitical.aphrodite.core.platform.PacketEventsProbe;
import dev.blitical.aphrodite.core.platform.PacketEventsState;
import dev.blitical.aphrodite.event.Events;
import dev.blitical.aphrodite.inventory.Screens;
import dev.blitical.aphrodite.reactive.Reactive;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.logging.Level;

record AphroditeCore(@NotNull String version, @NotNull Plugin host, @NotNull Reactive reactive,
        @NotNull Events events, @NotNull Screens screens, @NotNull PacketEventsProbe packetEvents)
        implements Aphrodite {

    AphroditeCore {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(host, "host");
        Objects.requireNonNull(reactive, "reactive");
        Objects.requireNonNull(events, "events");
        Objects.requireNonNull(screens, "screens");
        Objects.requireNonNull(packetEvents, "packetEvents");
    }

    @Override
    public boolean hasPacketEvents() {
        return packetEvents.state().isUsable();
    }

    @Override
    public void requirePacketEvents() {
        PacketEventsState state = packetEvents.state();
        if (state.isUsable()) {
            return;
        }
        IllegalStateException missing = new IllegalStateException("This feature needs PacketEvents v"
                + AphroditeBuildConstants.PACKETEVENTS_VERSION + " or newer, but PacketEvents is: " + state.describe());
        host.getLogger().log(Level.SEVERE, missing.getMessage(), missing);
        throw missing;
    }
}
