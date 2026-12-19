package dev.blitical.aphrodite.core.packet;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerAcknowledgeBlockChanges;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPlayerInventory;
import dev.blitical.aphrodite.hotbar.HotbarAction;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One player's **drawn hotbar**: what each slot shows, whether it draws right now, and which uses it already heard.
///
/// - Every [#show(int, org.bukkit.inventory.ItemStack)] gives its slot a new generation. A use carries the generation
///   the client was last sent, so core can drop a use aimed at something no longer there.
/// - Shown items are written on the viewer's thread and read on the network thread. Everything else here is network
///   thread only. Packets go out on the network thread, after everything queued before them.
final class DrawnHotbar implements PacketHooks.Hotbar {

    private final @NotNull HotbarPackets packets;
    private final @NotNull User user;
    private final @NotNull UUID player;
    private final @NotNull PacketHooks.HotbarInput input;
    private final @NotNull Shown @NotNull [] shown = new Shown[SLOTS];
    private final int @NotNull [] sent = new int[SLOTS];
    private final long @NotNull [] lastUseTick = new long[HotbarAction.values().length];
    private volatile boolean drawing;
    private volatile boolean closed;
    private long tick;

    DrawnHotbar(@NotNull HotbarPackets packets, @NotNull User user, @NotNull UUID player,
            @NotNull PacketHooks.HotbarInput input, boolean paused) {
        this.packets = Objects.requireNonNull(packets, "packets");
        this.user = Objects.requireNonNull(user, "user");
        this.player = Objects.requireNonNull(player, "player");
        this.input = Objects.requireNonNull(input, "input");
        this.drawing = !paused;
        Arrays.fill(shown, new Shown(ItemStack.EMPTY, 0));
        Arrays.fill(lastUseTick, -1);
    }

    @Override
    public void show(int slot, org.bukkit.inventory.@Nullable ItemStack item) {
        Objects.checkIndex(slot, SLOTS);
        ItemStack converted = item == null || item.isEmpty() ? ItemStack.EMPTY
                : SpigotConversionUtil.fromBukkitItemStack(item);
        synchronized (shown) {
            shown[slot] = new Shown(converted, shown[slot].generation() + 1);
        }
        WindowPackets.inWindowOrder(user, () -> {
            if (isDrawing()) {
                send(slot);
            }
        });
    }

    @Override
    public boolean isCurrent(int slot, int generation) {
        synchronized (shown) {
            return shown[slot].generation() == generation;
        }
    }

    @Override
    public void pause() {
        drawing = false;
    }

    @Override
    public void resume() {
        drawing = true;
        WindowPackets.inWindowOrder(user, () -> {
            if (isDrawing()) {
                for (int slot = 0; slot < SLOTS; slot++) {
                    send(slot);
                }
            }
        });
    }

    @Override
    public void close() {
        closed = true;
        packets.forget(player, this);
    }

    boolean isDrawing() {
        return drawing && !closed;
    }

    /// The item `slot` shows, for a packet about to leave with it. **Network thread.**
    @NotNull ItemStack sending(int slot) {
        Shown current;
        synchronized (shown) {
            current = shown[slot];
        }
        sent[slot] = current.generation();
        return current.item();
    }

    void heldChanged(int slot) {
        input.held(slot);
    }

    void clientTicked() {
        tick++;
    }

    /// Hears `action` on the held slot, unless it was already heard this client tick.
    ///
    /// @return whether it was new
    boolean use(int heldSlot, @NotNull HotbarAction action) {
        if (lastUseTick[action.ordinal()] == tick) {
            return false;
        }
        lastUseTick[action.ordinal()] = tick;
        input.used(heldSlot, sent[heldSlot], action);
        return true;
    }

    boolean usedThisTick(@NotNull HotbarAction action) {
        return lastUseTick[action.ordinal()] == tick;
    }

    /// Takes a use away from the server, and **settles what the client already predicted**.
    ///
    /// @param sequence the client's prediction sequence to acknowledge, or -1 if it predicted no block change
    void swallow(@NotNull PacketReceiveEvent event, int sequence) {
        event.setCancelled(true);
        if (sequence >= 0) {
            // Without it, a block the client placed in its own world would stay there.
            user.sendPacketSilently(new WrapperPlayServerAcknowledgeBlockChanges(sequence));
        }
    }

    /// Sends `slot` again, after the client changed it on its own, like by dropping from it.
    void redraw(int slot) {
        send(slot);
    }

    private void send(int slot) {
        user.sendPacketSilently(new WrapperPlayServerSetPlayerInventory(slot, sending(slot)));
    }

    private record Shown(@NotNull ItemStack item, int generation) {

        private Shown {
            Objects.requireNonNull(item, "item");
        }
    }
}
