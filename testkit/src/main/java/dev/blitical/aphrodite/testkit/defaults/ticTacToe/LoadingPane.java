package dev.blitical.aphrodite.testkit.defaults.ticTacToe;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.pane.AnimatedPane;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// A 3 by 3 spinner: **a tail of dark gray panes running clockwise** around a fixed center pane.
final class LoadingPane {

    private static final long TICKS_PER_FRAME = 3;
    private static final int TAIL = 3;
    private static final @NotNull List<Position> RING = List.of(
            Position.of(0, 0), Position.of(1, 0), Position.of(2, 0), Position.of(2, 1),
            Position.of(2, 2), Position.of(1, 2), Position.of(0, 2), Position.of(0, 1));
    private static final @NotNull Position CENTER = Position.of(1, 1);

    private LoadingPane() {
    }

    static @NotNull Pane<ItemCell> create() {
        Element<ItemCell> pane = Item.of(waitingPane());
        List<Pane<ItemCell>> frames = new ArrayList<>(RING.size());
        for (int head = 0; head < RING.size(); head++) {
            int frameHead = head;
            frames.add(canvas -> {
                canvas.set(CENTER.x(), CENTER.y(), pane);
                for (int offset = 0; offset < TAIL; offset++) {
                    Position cell = RING.get(Math.floorMod(frameHead - offset, RING.size()));
                    canvas.set(cell.x(), cell.y(), pane);
                }
            });
        }
        return AnimatedPane.of(TICKS_PER_FRAME, frames);
    }

    private static @NotNull ItemStack waitingPane() {
        ItemStack item = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE);
        item.editMeta(meta -> meta.displayName(Component.text("Waiting for an opponent...", NamedTextColor.GRAY)));
        return item;
    }
}
