package dev.blitical.aphrodite.core.inventory.input;

import dev.blitical.aphrodite.inventory.input.SignPrompt;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.TileState;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// A sign **only the viewer sees**, placed close enough for the client to let them edit it. Viewer's thread only.
///
/// It sits two blocks below their feet, which is usually inside the ground, and still in their own chunk, as Folia
/// requires.
final class FakeSign {

    private static final int DEPTH = 2;

    private FakeSign() {
    }

    /// Shows a sign with the prompt's lines to `viewer`.
    ///
    /// @return where it is
    static @NotNull Location place(@NotNull Player viewer, @NotNull SignPrompt prompt) {
        Location feet = viewer.getLocation();
        World world = feet.getWorld();
        int y = Math.clamp(feet.getBlockY() - DEPTH, world.getMinHeight(), world.getMaxHeight() - 1);
        Location at = new Location(world, feet.getBlockX(), y, feet.getBlockZ());

        Sign sign = (Sign) prompt.sign().createBlockData().createBlockState();
        SignSide front = sign.getSide(Side.FRONT);
        for (int line = 0; line < prompt.lines().size(); line++) {
            front.line(line, prompt.lines().get(line));
        }
        viewer.sendBlockChange(at, sign.getBlockData());
        viewer.sendBlockUpdate(at, sign);
        return at;
    }

    /// Shows `viewer` the real block at `at` again.
    static void restore(@NotNull Player viewer, @NotNull Location at) {
        if (!viewer.isOnline() || !viewer.getWorld().equals(at.getWorld())) {
            return;
        }
        Block block = at.getBlock();
        viewer.sendBlockChange(at, block.getBlockData());
        if (block.getState() instanceof TileState state) {
            viewer.sendBlockUpdate(at, state);
        }
    }
}
