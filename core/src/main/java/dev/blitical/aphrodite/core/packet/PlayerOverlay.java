package dev.blitical.aphrodite.core.packet;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import java.util.Arrays;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// What one player's **lower inventory shows** instead of their items, while a screen covers it. Any thread.
///
/// Its cells count like Bukkit's player inventory rows in a window: the three main rows first, then the hotbar.
final class PlayerOverlay {

    static final int CELLS = PacketHooks.Overlay.CELLS;

    private static final int HOTBAR = 27;
    private static final int MAIN_ROWS_START = 9;

    private final @NotNull Player viewer;
    private final int firstRawSlot;
    private final @NotNull ItemStack @NotNull [] shown = new ItemStack[CELLS];

    PlayerOverlay(@NotNull Player viewer, int firstRawSlot) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.firstRawSlot = firstRawSlot;
        Arrays.fill(shown, ItemStack.EMPTY);
    }

    @NotNull Player viewer() {
        return viewer;
    }

    int firstRawSlot() {
        return firstRawSlot;
    }

    synchronized void show(int cell, @NotNull ItemStack item) {
        shown[cell] = item;
    }

    synchronized @NotNull ItemStack at(int cell) {
        return shown[cell];
    }

    /// The cell raw slot `rawSlot` of the window shows, or -1 if it is outside the lower inventory.
    int cellOfRawSlot(int rawSlot) {
        int cell = rawSlot - firstRawSlot;
        return cell >= 0 && cell < CELLS ? cell : -1;
    }

    /// The cell player inventory slot `slot` shows, or -1 if it isn't in the lower inventory, like armor.
    static int cellOfInventorySlot(int slot) {
        if (slot >= 0 && slot < MAIN_ROWS_START) {
            return HOTBAR + slot;
        }
        return slot >= MAIN_ROWS_START && slot < CELLS ? slot - MAIN_ROWS_START : -1;
    }
}
