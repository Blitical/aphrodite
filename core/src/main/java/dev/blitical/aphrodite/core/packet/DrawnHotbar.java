package dev.blitical.aphrodite.core.packet;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPlayerInventory;
import dev.blitical.aphrodite.hotbar.HotbarAction;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One player's **drawn hotbar**: what each slot shows, and whether it draws right now.
///
/// Written on the viewer's thread, read on the network thread. Packets go out on the network thread, after everything
/// queued before them.
final class DrawnHotbar implements PacketHooks.Hotbar {

    private final @NotNull HotbarPackets packets;
    private final @NotNull User user;
    private final @NotNull UUID player;
    private final @NotNull PacketHooks.HotbarUses uses;
    private final @NotNull ItemStack @NotNull [] shown = new ItemStack[SLOTS];
    private volatile boolean drawing = true;
    private volatile boolean closed;

    DrawnHotbar(@NotNull HotbarPackets packets, @NotNull User user, @NotNull UUID player,
            @NotNull PacketHooks.HotbarUses uses) {
        this.packets = Objects.requireNonNull(packets, "packets");
        this.user = Objects.requireNonNull(user, "user");
        this.player = Objects.requireNonNull(player, "player");
        this.uses = Objects.requireNonNull(uses, "uses");
        Arrays.fill(shown, ItemStack.EMPTY);
    }

    @Override
    public void show(int slot, org.bukkit.inventory.@Nullable ItemStack item) {
        Objects.checkIndex(slot, SLOTS);
        ItemStack converted = item == null || item.isEmpty() ? ItemStack.EMPTY
                : SpigotConversionUtil.fromBukkitItemStack(item);
        synchronized (shown) {
            shown[slot] = converted;
        }
        WindowPackets.inWindowOrder(user, () -> {
            if (isDrawing()) {
                send(slot);
            }
        });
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

    @NotNull ItemStack at(int slot) {
        synchronized (shown) {
            return shown[slot];
        }
    }

    void used(int slot, @NotNull HotbarAction action) {
        if (isDrawing()) {
            uses.used(slot, action);
        }
    }

    private void send(int slot) {
        user.sendPacketSilently(new WrapperPlayServerSetPlayerInventory(slot, at(slot)));
    }
}
