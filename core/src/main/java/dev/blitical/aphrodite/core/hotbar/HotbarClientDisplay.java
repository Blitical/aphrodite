package dev.blitical.aphrodite.core.hotbar;

import dev.blitical.aphrodite.core.inventory.window.MapIds;
import dev.blitical.aphrodite.core.packet.PacketHooks;
import dev.blitical.aphrodite.inventory.display.ClientDisplay;
import dev.blitical.aphrodite.inventory.display.GhostRecipe;
import dev.blitical.aphrodite.inventory.display.MapPicture;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// The [ClientDisplay] of a hotbar screen. Map ids come from the same pool as inventory screens', so they never mix.
///
/// A hotbar has no crafting grid, so ghost recipes show nowhere.
record HotbarClientDisplay(@NotNull Player viewer, @NotNull PacketHooks hooks, @NotNull MapIds mapIds)
        implements ClientDisplay {

    HotbarClientDisplay {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(hooks, "hooks");
        Objects.requireNonNull(mapIds, "mapIds");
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
        hooks.showMap(viewer, mapId, picture.colors());
    }

    @Override
    public void showGhostRecipe(@NotNull GhostRecipe recipe) {
        Objects.requireNonNull(recipe, "recipe");
    }
}
