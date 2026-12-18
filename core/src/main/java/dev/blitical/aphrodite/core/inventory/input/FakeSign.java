package dev.blitical.aphrodite.core.inventory.input;

import dev.blitical.aphrodite.inventory.input.SignPrompt;
import io.papermc.paper.math.BlockPosition;
import io.papermc.paper.math.Position;
import java.util.Objects;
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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A sign **only the viewer sees**, placed close enough for the client to let them edit it. Viewer's thread only.
///
/// - It sits two blocks below their feet, which is usually inside the ground, and in their own region.
/// - The real block is **remembered when the sign appears**, so restoring it never reads a region the viewer may
///   have walked into meanwhile.
final class FakeSign {

    private static final int DEPTH = 2;

    private final @NotNull Location at;
    private final @NotNull BlockData realBlock;
    private final @Nullable TileState realState;

    private FakeSign(@NotNull Location at, @NotNull BlockData realBlock, @Nullable TileState realState) {
        this.at = Objects.requireNonNull(at, "at");
        this.realBlock = Objects.requireNonNull(realBlock, "realBlock");
        this.realState = realState;
    }

    /// Shows a sign with the prompt's lines to `viewer`.
    static @NotNull FakeSign place(@NotNull Player viewer, @NotNull SignPrompt prompt) {
        Location feet = viewer.getLocation();
        World world = feet.getWorld();
        int y = Math.clamp(feet.getBlockY() - DEPTH, world.getMinHeight(), world.getMaxHeight() - 1);
        Location at = new Location(world, feet.getBlockX(), y, feet.getBlockZ());
        Block block = at.getBlock();
        BlockState state = block.getState();
        FakeSign fake = new FakeSign(at, block.getBlockData(), state instanceof TileState tile ? tile : null);

        Sign sign = (Sign) prompt.sign().createBlockData().createBlockState();
        SignSide front = sign.getSide(Side.FRONT);
        for (int line = 0; line < prompt.lines().size(); line++) {
            front.line(line, prompt.lines().get(line));
        }
        viewer.sendBlockChange(at, sign.getBlockData());
        viewer.sendBlockUpdate(at, sign);
        return fake;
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

    /// Shows `viewer` the real block again, as it was when the sign appeared.
    void restore(@NotNull Player viewer) {
        if (!viewer.isOnline() || !viewer.getWorld().equals(at.getWorld())) {
            return;
        }
        viewer.sendBlockChange(at, realBlock);
        TileState state = realState;
        if (state != null) {
            viewer.sendBlockUpdate(at, state);
        }
    }
}
