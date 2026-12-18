package dev.blitical.aphrodite.core.inventory.input;

import dev.blitical.aphrodite.inventory.input.SignPrompt;
import io.papermc.paper.math.BlockPosition;
import io.papermc.paper.math.Position;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Sign;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/// A sign **only the viewer sees**, placed close enough for the client to let them edit it. Viewer's thread only.
///
/// - It sits a few blocks below their feet, which is usually inside the ground. Successive signs take turns over
///   [#SPOTS] spots, so a late reply to one never lands on the next.
/// - Taking it away shows **the block as it is by then**, read on the thread that owns it.
final class FakeSign {

    /// How many spots a viewer's signs take turns over.
    static final int SPOTS = 4;

    private static final int @NotNull [] @NotNull [] OFFSETS = {{0, -2, 0}, {0, -3, 0}, {1, -2, 0}, {0, -2, 1}};

    private final @NotNull Location at;

    private FakeSign(@NotNull Location at) {
        this.at = Objects.requireNonNull(at, "at");
    }

    /// Shows a sign with the prompt's lines to `viewer`, at spot `spot` of theirs.
    static @NotNull FakeSign place(@NotNull Player viewer, @NotNull SignPrompt prompt, int spot) {
        int[] offset = OFFSETS[Objects.checkIndex(spot, SPOTS)];
        Location feet = viewer.getLocation();
        World world = feet.getWorld();
        int y = Math.clamp(feet.getBlockY() + offset[1], world.getMinHeight(), world.getMaxHeight() - 1);
        Location at = new Location(world, feet.getBlockX() + offset[0], y, feet.getBlockZ() + offset[2]);

        Sign sign = (Sign) prompt.sign().createBlockData().createBlockState();
        SignSide front = sign.getSide(Side.FRONT);
        for (int line = 0; line < prompt.lines().size(); line++) {
            front.line(line, prompt.lines().get(line));
        }
        viewer.sendBlockChange(at, sign.getBlockData());
        viewer.sendBlockUpdate(at, sign);
        return new FakeSign(at);
    }

    @NotNull World world() {
        return at.getWorld();
    }

    @NotNull BlockPosition position() {
        return Position.block(at);
    }

    /// Opens the sign's editor for `viewer`.
    void open(@NotNull Player viewer) {
        viewer.openVirtualSign(position(), Side.FRONT);
    }

    /// Shows `viewer` the real block again. It is read where it lives, then shown on the viewer's thread.
    void restore(@NotNull Player viewer, @NotNull Plugin host) {
        if (Bukkit.isOwnedByCurrentRegion(at)) {
            if (isLoaded()) {
                Block block = at.getBlock();
                show(viewer, block.getBlockData(), block.getState());
            }
            return;
        }
        host.getServer().getRegionScheduler().execute(host, at, () -> {
            if (!isLoaded()) {
                return;
            }
            Block block = at.getBlock();
            BlockData data = block.getBlockData();
            BlockState state = block.getState();
            viewer.getScheduler().run(host, task -> show(viewer, data, state), null);
        });
    }

    /// An unloaded block is gone from the client too, so there is nothing to show again.
    private boolean isLoaded() {
        return at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4);
    }

    private void show(@NotNull Player viewer, @NotNull BlockData data, @NotNull BlockState state) {
        if (!viewer.isOnline() || !viewer.getWorld().equals(at.getWorld())) {
            return;
        }
        viewer.sendBlockChange(at, data);
        if (state instanceof TileState tile) {
            viewer.sendBlockUpdate(at, tile);
        }
    }
}
