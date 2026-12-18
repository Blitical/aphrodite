package dev.blitical.aphrodite.core.inventory.window;

import dev.blitical.aphrodite.core.packet.PacketFeatures;
import dev.blitical.aphrodite.inventory.display.ClientDisplay;
import dev.blitical.aphrodite.inventory.display.GhostRecipe;
import dev.blitical.aphrodite.inventory.display.MapPicture;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// The [ClientDisplay] of one screen.
///
/// Map ids count down from the largest id, which real maps, counting up from 0, never reach.
public final class SessionClientDisplay implements ClientDisplay {

    private static final @NotNull AtomicInteger NEXT_MAP_ID = new AtomicInteger(Integer.MAX_VALUE);

    private final @NotNull Player viewer;
    private final @NotNull PacketFeatures packets;

    public SessionClientDisplay(@NotNull Player viewer, @NotNull PacketFeatures packets) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.packets = Objects.requireNonNull(packets, "packets");
    }

    @Override
    public int reserveMapId() {
        return NEXT_MAP_ID.getAndDecrement();
    }

    @Override
    public void showMap(int mapId, @NotNull MapPicture picture) {
        packets.require().showMap(viewer, mapId, picture.colors());
    }

    @Override
    public void showGhostRecipe(@NotNull GhostRecipe recipe) {
        packets.require().showGhostRecipe(viewer, recipe.width(), recipe.height(), recipe.ingredients(),
                recipe.result());
    }
}
