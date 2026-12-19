package dev.blitical.aphrodite.core.inventory.window;

import dev.blitical.aphrodite.core.canvas.CanvasSession;
import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.layout.Transparency;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.ObjIntConsumer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The **player's own inventory below a screen**, drawn over with the screen's items. Needs PacketEvents.
///
/// - Its canvas is 9 wide and 4 tall: the three main rows, then the hotbar.
/// - It only draws over windows that show all of the player's slots. Each window's own slot numbers are used, since
///   menus place the player's slots differently.
/// - The server still holds the real items. Nothing here changes them.
/// - Owning thread only.
public final class LowerInventory {

    /// Columns of the lower inventory.
    public static final int WIDTH = 9;
    /// Rows of the lower inventory: three main rows and the hotbar.
    public static final int HEIGHT = 4;

    private static final int CELLS = WIDTH * HEIGHT;
    private static final int HOTBAR_CELL = 27;
    private static final int HOTBAR_SIZE = 9;

    private final @NotNull CanvasSession<ItemCell> canvas;
    private final @NotNull ObjIntConsumer<@Nullable ItemStack> changed;
    private final @Nullable ItemStack @NotNull [] drawn = new ItemStack[CELLS];
    private int @Nullable [] cellOfRawSlot;

    /// @param changed hears each cell that changed, with its item
    public LowerInventory(@NotNull Scope scope, @NotNull Player viewer, @NotNull Transparency<ItemCell> transparency,
            @NotNull EventInterest interest, @NotNull ObjIntConsumer<@Nullable ItemStack> changed) {
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(viewer, "viewer");
        this.changed = Objects.requireNonNull(changed, "changed");
        this.canvas = new CanvasSession<>(scope, viewer, transparency, interest, WIDTH, HEIGHT);
        for (int cell = 0; cell < CELLS; cell++) {
            int drawnCell = cell;
            scope.effect(() -> draw(drawnCell));
        }
    }

    public @NotNull Canvas<ItemCell> canvas() {
        return canvas.canvas();
    }

    /// What `cell` shows, or null if nothing.
    public @Nullable ItemStack drawn(int cell) {
        return drawn[cell];
    }

    /// The cell raw slot `rawSlot` of the open window shows, or -1 if it isn't drawn over.
    public int cellOf(int rawSlot) {
        int[] cells = cellOfRawSlot;
        return cells != null && rawSlot >= 0 && rawSlot < cells.length ? cells[rawSlot] : -1;
    }

    /// Delivers an aimed event to the elements drawn in `cell`.
    public void dispatch(@NotNull Dispatch dispatch, int cell) {
        canvas.dispatch(dispatch, cell);
    }

    /// Starts drawing over `view`.
    ///
    /// @return the raw slot of `view` showing each cell, or null if `view` doesn't show all of the player's slots
    int @Nullable [] attach(@NotNull InventoryView view) {
        int[] rawSlots = new int[CELLS];
        Arrays.fill(rawSlots, -1);
        int count = view.countSlots();
        for (int rawSlot = 0; rawSlot < count; rawSlot++) {
            if (view.getInventory(rawSlot) instanceof PlayerInventory) {
                // Views count armor and offhand too, past the window's end, wrapping onto the main rows.
                int cell = cellOfInventorySlot(view.convertSlot(rawSlot));
                if (cell >= 0 && rawSlots[cell] < 0) {
                    rawSlots[cell] = rawSlot;
                }
            }
        }
        if (Arrays.stream(rawSlots).anyMatch(rawSlot -> rawSlot < 0)) {
            cellOfRawSlot = null;
            return null;
        }
        int[] cells = new int[count];
        Arrays.fill(cells, -1);
        for (int cell = 0; cell < CELLS; cell++) {
            cells[rawSlots[cell]] = cell;
        }
        cellOfRawSlot = cells;
        return rawSlots;
    }

    /// Stops drawing, because the window went away.
    void detach() {
        cellOfRawSlot = null;
    }

    private void draw(int cell) {
        ItemStack item = canvas.cell(cell).get() instanceof ItemCell.Filled(ItemStack filled) ? filled : null;
        drawn[cell] = item;
        changed.accept(item, cell);
    }

    private static int cellOfInventorySlot(int slot) {
        if (slot >= 0 && slot < HOTBAR_SIZE) {
            return HOTBAR_CELL + slot;
        }
        return slot >= HOTBAR_SIZE && slot < CELLS ? slot - HOTBAR_SIZE : -1;
    }
}
