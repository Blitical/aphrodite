package dev.blitical.aphrodite.core.platform;

import java.util.Objects;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Finds out whether PacketEvents is installed, enabled and recent enough. **Any thread.**
///
/// - It looks again on every call until PacketEvents is usable, so a PacketEvents that enables after Aphrodite is
///   still picked up.
/// - Once usable, the answer is remembered **while that same PacketEvents stays enabled**. A disabled or reloaded
///   PacketEvents is looked at again.
public final class PacketEventsProbe {

    private static final @NotNull String PLUGIN_NAME = "packetevents";

    private final @NotNull Plugin host;
    private volatile @Nullable Usable usable;

    public PacketEventsProbe(@NotNull Plugin host) {
        this.host = Objects.requireNonNull(host, "host");
    }

    public @NotNull PacketEventsState state() {
        Plugin plugin = host.getServer().getPluginManager().getPlugin(PLUGIN_NAME);
        Usable known = usable;
        if (known != null && known.plugin() == plugin && plugin.isEnabled()) {
            return known.state();
        }
        usable = null;

        if (plugin == null) {
            return new PacketEventsState(PacketEventsStatus.NOT_DETECTED, null);
        }
        if (!plugin.isEnabled()) {
            return new PacketEventsState(PacketEventsStatus.NOT_ENABLED, plugin.getPluginMeta().getVersion());
        }

        PacketEventsState checked = PacketEventsVersions.check();
        if (checked.isUsable()) {
            usable = new Usable(plugin, checked);
        }
        return checked;
    }

    /// The PacketEvents plugin instance if it is usable now, or null. A new instance means PacketEvents reloaded.
    public @Nullable Plugin usablePlugin() {
        state();
        Usable known = usable;
        return known == null ? null : known.plugin();
    }

    private record Usable(@NotNull Plugin plugin, @NotNull PacketEventsState state) {
    }
}
