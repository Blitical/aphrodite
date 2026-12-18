package dev.blitical.aphrodite.core.platform;

import java.util.Objects;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Finds out whether PacketEvents is installed, enabled and recent enough. **Any thread.**
///
/// It looks again on every call until PacketEvents is usable, so a PacketEvents that enables after Aphrodite is
/// still picked up. Once usable, the answer is remembered.
public final class PacketEventsProbe {

    private static final @NotNull String PLUGIN_NAME = "packetevents";

    private final @NotNull Plugin host;
    private volatile @Nullable PacketEventsState usable;

    public PacketEventsProbe(@NotNull Plugin host) {
        this.host = Objects.requireNonNull(host, "host");
    }

    public @NotNull PacketEventsState state() {
        PacketEventsState known = usable;
        if (known != null) {
            return known;
        }

        Plugin plugin = host.getServer().getPluginManager().getPlugin(PLUGIN_NAME);
        if (plugin == null) {
            return new PacketEventsState(PacketEventsStatus.NOT_DETECTED, null);
        }
        if (!plugin.isEnabled()) {
            return new PacketEventsState(PacketEventsStatus.NOT_ENABLED, plugin.getPluginMeta().getVersion());
        }

        PacketEventsState checked = PacketEventsVersions.check();
        if (checked.isUsable()) {
            usable = checked;
        }
        return checked;
    }
}
