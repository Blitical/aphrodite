package dev.blitical.aphrodite.core.inventory.window;

import dev.blitical.aphrodite.core.canvas.CanvasSession;
import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.layout.Transparency;
import dev.blitical.aphrodite.core.packet.PacketHooks;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The **player's own inventory below a screen**, drawn over with the screen's items. Needs PacketEvents.
///
/// - Its canvas is 9 wide and 4 tall: the three main rows, then the hotbar.
/// - It only draws while the screen's window shows. The player sees their real items again afterwards.
/// - The server still holds the real items. Nothing here changes them.
/// - Owning thread only.
public final class LowerInventory {

    /// Columns of the lower inventory.
    public static final int WIDTH = 9;
    /// Rows of the lower inventory: three main rows and the hotbar.
    public static final int HEIGHT = 4;

    private final @NotNull Player viewer;
    private final @NotNull PacketHooks hooks;
    private final @NotNull CanvasSession<ItemCell> canvas;
    private final @Nullable ItemStack @NotNull [] drawn = new ItemStack[WIDTH * HEIGHT];
    private @Nullable PacketHooks.Overlay overlay;
    private int firstRawSlot = -1;

    public LowerInventory(@NotNull Scope scope, @NotNull Player viewer, @NotNull PacketHooks hooks,
            @NotNull Transparency<ItemCell> transparency, @NotNull EventInterest interest) {
        Objects.requireNonNull(scope, "scope");
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.hooks = Objects.requireNonNull(hooks, "hooks");
        this.canvas = new CanvasSession<>(scope, viewer, transparency, interest, WIDTH, HEIGHT);
        for (int cell = 0; cell < drawn.length; cell++) {
            int drawnCell = cell;
            scope.effect(() -> draw(drawnCell));
        }
        scope.onCleanup(this::hide);
    }

    public @NotNull Canvas<ItemCell> canvas() {
        return canvas.canvas();
    }

    /// The cell raw slot `rawSlot` of the window shows, or -1 if it isn't below the screen, or nothing is drawn.
    public int cellOf(int rawSlot) {
        int cell = rawSlot - firstRawSlot;
        return overlay != null && cell >= 0 && cell < drawn.length ? cell : -1;
    }

    /// Delivers an aimed event to the elements drawn in `cell`.
    public void dispatch(@NotNull Dispatch dispatch, int cell) {
        canvas.dispatch(dispatch, cell);
    }

    /// Starts drawing over the window that just opened, whose lower inventory starts at raw slot `firstRawSlot`.
    public void show(int firstRawSlot) {
        if (overlay != null && this.firstRawSlot == firstRawSlot) {
            return;
        }
        hide();
        this.firstRawSlot = firstRawSlot;
        PacketHooks.Overlay started = hooks.overlay(viewer, firstRawSlot);
        overlay = started;
        for (int cell = 0; cell < drawn.length; cell++) {
            started.show(cell, drawn[cell]);
        }
    }

    /// Stops drawing, because the window went away or belongs to another screen now.
    public void hide() {
        PacketHooks.Overlay shown = overlay;
        overlay = null;
        if (shown != null) {
            shown.close();
        }
    }

    private void draw(int cell) {
        ItemStack item = canvas.cell(cell).get() instanceof ItemCell.Filled(ItemStack filled) ? filled : null;
        drawn[cell] = item;
        PacketHooks.Overlay shown = overlay;
        if (shown != null) {
            shown.show(cell, item);
        }
    }
}
