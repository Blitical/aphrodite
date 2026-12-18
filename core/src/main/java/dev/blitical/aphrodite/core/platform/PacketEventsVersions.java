package dev.blitical.aphrodite.core.platform;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.util.PEVersion;
import dev.blitical.aphrodite.core.AphroditeBuildConstants;
import org.jetbrains.annotations.NotNull;

/// **The only class that touches PacketEvents directly.** Only load it once the plugin is known to be enabled.
final class PacketEventsVersions {

    private PacketEventsVersions() {
    }

    static @NotNull PacketEventsState check() {
        try {
            PacketEventsAPI<?> api = PacketEvents.getAPI();
            if (api == null || !api.isInitialized()) {
                return new PacketEventsState(PacketEventsStatus.NOT_ENABLED, null);
            }

            PEVersion installed = api.getVersion();
            String version = installed.toStringWithoutSnapshot();
            if (installed.isOlderThan(PEVersion.fromString(AphroditeBuildConstants.PACKETEVENTS_VERSION))) {
                return new PacketEventsState(PacketEventsStatus.UNSUPPORTED_VERSION, version);
            }
            if (api.getServerManager().getVersion() == ServerVersion.ERROR) {
                return new PacketEventsState(PacketEventsStatus.UNSUPPORTED_SERVER, version);
            }
            return new PacketEventsState(PacketEventsStatus.ENABLED, version);
        } catch (LinkageError incompatible) {
            // A PacketEvents too old or too new to have the classes and methods Aphrodite was built against.
            return new PacketEventsState(PacketEventsStatus.UNSUPPORTED_VERSION, null);
        }
    }
}
