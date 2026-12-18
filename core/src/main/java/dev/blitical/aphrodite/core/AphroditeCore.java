package dev.blitical.aphrodite.core;

import dev.blitical.aphrodite.Aphrodite;
import dev.blitical.aphrodite.core.packet.PacketFeatures;
import dev.blitical.aphrodite.event.Events;
import dev.blitical.aphrodite.inventory.Screens;
import dev.blitical.aphrodite.reactive.Reactive;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

record AphroditeCore(@NotNull String version, @NotNull Plugin host, @NotNull Reactive reactive,
        @NotNull Events events, @NotNull Screens screens, @NotNull PacketFeatures packetEvents)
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
        return packetEvents.probe().state().isUsable();
    }

    @Override
    public void requirePacketEvents() {
        packetEvents.require();
    }
}
