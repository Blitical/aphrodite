package dev.blitical.aphrodite.core.inventory.window;

import dev.blitical.aphrodite.core.packet.PacketFeatures;
import dev.blitical.aphrodite.inventory.display.ClientDisplay;
import dev.blitical.aphrodite.inventory.display.GhostRecipe;
import dev.blitical.aphrodite.inventory.display.MapPicture;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// The [ClientDisplay] of one screen. Ghost recipes stay with the screen, so each of its windows shows them.
public final class SessionClientDisplay implements ClientDisplay {

    private final @NotNull Player viewer;
    private final @NotNull PacketFeatures packets;
    private final @NotNull SessionPackets windows;
    private final @NotNull MapIds mapIds;

    public SessionClientDisplay(@NotNull Player viewer, @NotNull PacketFeatures packets,
            @NotNull SessionPackets windows, @NotNull MapIds mapIds) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.packets = Objects.requireNonNull(packets, "packets");
        this.windows = Objects.requireNonNull(windows, "windows");
        this.mapIds = Objects.requireNonNull(mapIds, "mapIds");
    }

    @Override
    public int reserveMapId() {
        return mapIds.reserve(viewer.getUniqueId());
    }

    @Override
    public void releaseMapId(int mapId) {
        mapIds.release(viewer.getUniqueId(), mapId);
    }

    @Override
    public void showMap(int mapId, @NotNull MapPicture picture) {
        packets.require().showMap(viewer, mapId, picture.colors());
    }

    @Override
    public void showGhostRecipe(@NotNull GhostRecipe recipe) {
        packets.require();
        windows.ghost(recipe);
    }
}
