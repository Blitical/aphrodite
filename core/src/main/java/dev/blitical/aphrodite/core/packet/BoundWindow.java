package dev.blitical.aphrodite.core.packet;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.recipe.display.ShapedCraftingRecipeDisplay;
import com.github.retrooper.packetevents.protocol.recipe.display.slot.EmptySlotDisplay;
import com.github.retrooper.packetevents.protocol.recipe.display.slot.ItemStackSlotDisplay;
import com.github.retrooper.packetevents.protocol.recipe.display.slot.SlotDisplay;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCraftRecipeResponse;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Packet work bound to **one window**: staged before it opens, bound to its id as its open packet leaves, and inert
/// once closed or replaced.
///
/// Its settings are written on the viewer's thread and read on the network thread, so they are volatile. Packets go
/// out on the network thread, after everything queued before them.
final class BoundWindow implements PacketHooks.Window {

    private static final int STATE_ID_MASK = 32767;

    private final @NotNull WindowPackets packets;
    private final @NotNull User user;
    private final @NotNull UUID player;
    private volatile int containerId = -1;
    private volatile int type;
    private volatile boolean closed;
    private volatile @Nullable Component title;
    private volatile @Nullable BooleanSupplier holding;
    private volatile @Nullable Runnable held;
    private volatile @Nullable OverlayCells overlay;
    private volatile @Nullable ShapedCraftingRecipeDisplay ghost;

    BoundWindow(@NotNull WindowPackets packets, @NotNull User user, @NotNull UUID player) {
        this.packets = Objects.requireNonNull(packets, "packets");
        this.user = Objects.requireNonNull(user, "user");
        this.player = Objects.requireNonNull(player, "player");
    }

    @Override
    public int containerId() {
        return containerId;
    }

    @Override
    public void title(@NotNull Component shown) {
        title = Objects.requireNonNull(shown, "shown");
        WindowPackets.inWindowOrder(user, () -> {
            if (isActive()) {
                replay();
            }
        });
    }

    @Override
    public void holdClose(@NotNull BooleanSupplier holdingNow, @NotNull Runnable whenHeld) {
        held = Objects.requireNonNull(whenHeld, "whenHeld");
        holding = Objects.requireNonNull(holdingNow, "holdingNow");
    }

    @Override
    public void overlay(int @NotNull [] rawSlots) {
        if (rawSlots.length != OverlayCells.CELLS) {
            throw new IllegalArgumentException("An overlay has " + OverlayCells.CELLS + " cells, got "
                    + rawSlots.length);
        }
        overlay = new OverlayCells(rawSlots);
    }

    @Override
    public void showOverlay(int cell, org.bukkit.inventory.@Nullable ItemStack item) {
        OverlayCells cells = overlay;
        if (cells == null) {
            throw new IllegalStateException("This window has no overlay");
        }
        cells.show(Objects.checkIndex(cell, OverlayCells.CELLS), convert(item));
        WindowPackets.inWindowOrder(user, () -> {
            TrackedWindow window = packets.window(player);
            if (!isActive() || window == null) {
                return;
            }
            // A new state id, so a click made on what was shown before counts as stale.
            int stateId = (window.stateId() + 1) & STATE_ID_MASK;
            packets.track(player, window.withStateId(stateId));
            user.sendPacketSilently(new WrapperPlayServerSetSlot(containerId, stateId, cells.rawSlot(cell),
                    cells.at(cell)));
        });
    }

    @Override
    public void ghostRecipe(int width, int height, @NotNull List<org.bukkit.inventory.@Nullable ItemStack> ingredients,
            org.bukkit.inventory.@NotNull ItemStack result) {
        if (ingredients.size() != width * height) {
            throw new IllegalArgumentException("A " + width + " × " + height + " recipe has " + width * height
                    + " ingredients, got " + ingredients.size());
        }
        List<SlotDisplay<?>> grid = new ArrayList<>(ingredients.size());
        for (org.bukkit.inventory.ItemStack ingredient : ingredients) {
            grid.add(display(ingredient));
        }
        ghost = new ShapedCraftingRecipeDisplay(width, height, grid, display(result), EmptySlotDisplay.INSTANCE);
        WindowPackets.inWindowOrder(user, () -> {
            if (isActive()) {
                sendGhost();
            }
        });
    }

    @Override
    public void close() {
        closed = true;
        packets.forgetWindow(player, this);
    }

    boolean isClosed() {
        return closed;
    }

    /// Whether the client shows this window right now. **Network thread.**
    boolean isActive() {
        TrackedWindow window = packets.window(player);
        return !closed && containerId >= 0 && window != null && window.containerId() == containerId
                && packets.isBound(player, this);
    }

    /// Takes the id of the window opening now. **Network thread.**
    ///
    /// @return the title the open packet should carry instead of its own, or null to keep it
    @Nullable Component bind(int openedId, int openedType) {
        containerId = openedId;
        type = openedType;
        return title;
    }

    /// Shows this window to the client again, as it was. **Network thread.**
    void replay() {
        TrackedWindow window = packets.window(player);
        if (window == null) {
            return;
        }
        Component shown = title != null ? title : window.title();
        user.sendPacketSilently(new WrapperPlayServerOpenWindow(containerId, type, shown));
        packets.track(player, window.withTitle(shown));
        sendGhost();
    }

    /// Runs once the window opened. **Network thread.**
    void opened() {
        if (isActive()) {
            sendGhost();
        }
    }

    boolean holds() {
        BooleanSupplier check = holding;
        return check != null && held != null && check.getAsBoolean();
    }

    void whenHeld() {
        Runnable callback = held;
        if (callback != null) {
            callback.run();
        }
    }

    @Nullable OverlayCells overlayCells() {
        return overlay;
    }

    private void sendGhost() {
        ShapedCraftingRecipeDisplay shown = ghost;
        if (shown != null) {
            user.sendPacketSilently(new WrapperPlayServerCraftRecipeResponse(containerId, shown));
        }
    }

    private static @NotNull ItemStack convert(org.bukkit.inventory.@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? ItemStack.EMPTY : SpigotConversionUtil.fromBukkitItemStack(item);
    }

    private static @NotNull SlotDisplay<?> display(org.bukkit.inventory.@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? EmptySlotDisplay.INSTANCE : new ItemStackSlotDisplay(convert(item));
    }
}
