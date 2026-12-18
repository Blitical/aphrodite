package dev.blitical.aphrodite.core.packet;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import java.util.Arrays;
import org.jetbrains.annotations.NotNull;

/// What a window's **lower inventory shows** instead of the player's items. Any thread.
///
/// Cells count the three main rows first, then the hotbar. Each cell knows the raw slot of the window that shows it,
/// since menus place the player's slots differently, like a crafter with its result after them.
final class OverlayCells {

    static final int CELLS = PacketHooks.Window.OVERLAY_CELLS;

    private static final int HOTBAR = 27;
    private static final int MAIN_ROWS_START = 9;

    private final int @NotNull [] rawSlots;
    private final int @NotNull [] cellOfRawSlot;
    private final @NotNull ItemStack @NotNull [] shown = new ItemStack[CELLS];

    /// @param rawSlots the raw slot of each cell, all within the window
    OverlayCells(int @NotNull [] rawSlots) {
        this.rawSlots = rawSlots.clone();
        int highest = Arrays.stream(this.rawSlots).max().orElse(-1);
        this.cellOfRawSlot = new int[highest + 1];
        Arrays.fill(cellOfRawSlot, -1);
        for (int cell = 0; cell < CELLS; cell++) {
            cellOfRawSlot[this.rawSlots[cell]] = cell;
        }
        Arrays.fill(shown, ItemStack.EMPTY);
    }

    int rawSlot(int cell) {
        return rawSlots[cell];
    }

    /// The cell raw slot `rawSlot` shows, or -1 if it isn't one of the player's slots.
    int cellOfRawSlot(int rawSlot) {
        return rawSlot >= 0 && rawSlot < cellOfRawSlot.length ? cellOfRawSlot[rawSlot] : -1;
    }

    synchronized void show(int cell, @NotNull ItemStack item) {
        shown[cell] = item;
    }

    synchronized @NotNull ItemStack at(int cell) {
        return shown[cell];
    }

    /// The cell player inventory slot `slot` shows, or -1 if it isn't in the lower inventory, like armor.
    static int cellOfInventorySlot(int slot) {
        if (slot >= 0 && slot < MAIN_ROWS_START) {
            return HOTBAR + slot;
        }
        return slot >= MAIN_ROWS_START && slot < MAIN_ROWS_START + HOTBAR ? slot - MAIN_ROWS_START : -1;
    }
}
