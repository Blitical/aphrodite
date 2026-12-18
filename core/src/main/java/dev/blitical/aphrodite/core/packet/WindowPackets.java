package dev.blitical.aphrodite.core.packet;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.netty.channel.ChannelHelper;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientCloseWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPlayerInventory;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Everything about **the window each client shows**: which one it is, retitling it, holding it open, stale clicks
/// and the lower inventory overlay.
///
/// - Tracking and rewriting run on each player's network thread, in the order packets leave.
/// - Packets about the window are sent **from that thread too**, after everything the server queued before. So they
///   always name the window the client has by then, even right after the server opened a new one.
final class WindowPackets {

    private static final long RESYNC_DELAY_TICKS = 2;

    private final @NotNull Plugin host;
    private final @NotNull Map<UUID, TrackedWindow> windows = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, StaleClicks> clicks = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, PlayerOverlay> overlays = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, CloseHold> holds = new ConcurrentHashMap<>();

    WindowPackets(@NotNull Plugin host) {
        this.host = Objects.requireNonNull(host, "host");
    }

    /// The window `player`'s client shows, or null if none or unknown.
    @Nullable TrackedWindow window(@NotNull UUID player) {
        return windows.get(player);
    }

    /// Shows `title` on the open window without reopening it.
    ///
    /// @return `false` if the client's window is unknown, so nothing was sent
    boolean retitle(@NotNull User user, @NotNull UUID player, @NotNull Component title) {
        if (!windows.containsKey(player)) {
            return false;
        }
        inWindowOrder(user, () -> {
            TrackedWindow window = windows.get(player);
            if (window != null) {
                user.sendPacketSilently(new WrapperPlayServerOpenWindow(window.containerId(), window.type(), title));
                windows.put(player, window.withTitle(title));
            }
        });
        return true;
    }

    /// Runs `send` with the client's window, if it has one by the time everything queued before is sent.
    void withWindow(@NotNull User user, @NotNull UUID player, @NotNull Consumer<TrackedWindow> send) {
        inWindowOrder(user, () -> {
            TrackedWindow window = windows.get(player);
            if (window != null) {
                send.accept(window);
            }
        });
    }

    boolean clickedStale(@NotNull UUID player, int rawSlot) {
        StaleClicks recent = clicks.get(player);
        return recent != null && recent.take(rawSlot);
    }

    @NotNull PacketHooks.Hook holdClose(@NotNull UUID player, @NotNull BooleanSupplier holding,
            @NotNull Runnable held) {
        CloseHold hold = new CloseHold(holding, held);
        holds.put(player, hold);
        return () -> holds.remove(player, hold);
    }

    @NotNull PacketHooks.Overlay overlay(@NotNull User user, @NotNull Player viewer, int firstRawSlot) {
        UUID player = viewer.getUniqueId();
        PlayerOverlay overlay = new PlayerOverlay(viewer, firstRawSlot);
        PlayerOverlay replaced = overlays.put(player, overlay);
        if (replaced != null) {
            resync(replaced.viewer());
        }
        return new PacketHooks.Overlay() {

            @Override
            public void show(int cell, org.bukkit.inventory.@Nullable ItemStack item) {
                ItemStack shown = item == null || item.isEmpty() ? ItemStack.EMPTY
                        : SpigotConversionUtil.fromBukkitItemStack(item);
                overlay.show(Objects.checkIndex(cell, PlayerOverlay.CELLS), shown);
                withWindow(user, player, window -> {
                    if (overlays.get(player) == overlay) {
                        user.sendPacketSilently(new WrapperPlayServerSetSlot(window.containerId(), window.stateId(),
                                overlay.firstRawSlot() + cell, overlay.at(cell)));
                    }
                });
            }

            @Override
            public void close() {
                if (overlays.remove(player, overlay)) {
                    resync(viewer);
                }
            }
        };
    }

    void onSend(@NotNull PacketSendEvent event, @NotNull UUID player) {
        PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Server.OPEN_WINDOW) {
            WrapperPlayServerOpenWindow packet = new WrapperPlayServerOpenWindow(event);
            windows.put(player, new TrackedWindow(packet.getContainerId(), packet.getType(), packet.getTitle(), 0));
        } else if (type == PacketType.Play.Server.CLOSE_WINDOW) {
            windowClosed(player);
        } else if (type == PacketType.Play.Server.WINDOW_ITEMS) {
            onWindowItems(event, player);
        } else if (type == PacketType.Play.Server.SET_SLOT) {
            onSetSlot(event, player);
        } else if (type == PacketType.Play.Server.SET_PLAYER_INVENTORY) {
            onSetPlayerInventory(event, player);
        }
    }

    void onReceive(@NotNull PacketReceiveEvent event, @NotNull UUID player) {
        PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Client.CLICK_WINDOW) {
            WrapperPlayClientClickWindow packet = new WrapperPlayClientClickWindow(event);
            // Drag steps fire no click event of their own.
            if (packet.getWindowClickType() == WrapperPlayClientClickWindow.WindowClickType.QUICK_CRAFT) {
                return;
            }
            TrackedWindow window = windows.get(player);
            boolean stale = window != null && packet.getWindowId() == window.containerId()
                    && packet.getStateId().map(state -> state != window.stateId()).orElse(false);
            clicks.computeIfAbsent(player, ignored -> new StaleClicks()).add(packet.getSlot(), stale);
        } else if (type == PacketType.Play.Client.CLOSE_WINDOW) {
            onClientClose(event, player);
        }
    }

    void forget(@NotNull UUID player) {
        windows.remove(player);
        clicks.remove(player);
        overlays.remove(player);
        holds.remove(player);
    }

    private void onClientClose(@NotNull PacketReceiveEvent event, @NotNull UUID player) {
        TrackedWindow window = windows.get(player);
        if (window == null || new WrapperPlayClientCloseWindow(event).getWindowId() != window.containerId()) {
            return;
        }
        CloseHold hold = holds.get(player);
        if (hold != null && hold.holding().getAsBoolean()) {
            // The server never hears of it. The client gets the same window back, and the screen refills it.
            event.setCancelled(true);
            event.getUser().sendPacketSilently(new WrapperPlayServerOpenWindow(window.containerId(), window.type(),
                    window.title()));
            hold.held().run();
            return;
        }
        windowClosed(player);
    }

    /// The client's inventory still shows the overlay once its window is gone, so it gets the real items again.
    private void windowClosed(@NotNull UUID player) {
        windows.remove(player);
        PlayerOverlay overlay = overlays.get(player);
        if (overlay != null) {
            resync(overlay.viewer());
        }
    }

    private void onWindowItems(@NotNull PacketSendEvent event, @NotNull UUID player) {
        WrapperPlayServerWindowItems packet = new WrapperPlayServerWindowItems(event);
        TrackedWindow window = windows.get(player);
        if (window == null || packet.getWindowId() != window.containerId()) {
            return;
        }
        windows.put(player, window.withStateId(packet.getStateId()));
        PlayerOverlay overlay = overlays.get(player);
        if (overlay == null) {
            return;
        }
        List<ItemStack> items = new ArrayList<>(packet.getItems());
        int first = overlay.firstRawSlot();
        for (int cell = 0; cell < PlayerOverlay.CELLS && first + cell < items.size(); cell++) {
            items.set(first + cell, overlay.at(cell));
        }
        packet.setItems(items);
        event.markForReEncode(true);
    }

    private void onSetSlot(@NotNull PacketSendEvent event, @NotNull UUID player) {
        WrapperPlayServerSetSlot packet = new WrapperPlayServerSetSlot(event);
        TrackedWindow window = windows.get(player);
        if (window == null || packet.getWindowId() != window.containerId()) {
            return;
        }
        windows.put(player, window.withStateId(packet.getStateId()));
        PlayerOverlay overlay = overlays.get(player);
        int cell = overlay == null ? -1 : overlay.cellOfRawSlot(packet.getSlot());
        if (cell >= 0) {
            packet.setItem(overlay.at(cell));
            event.markForReEncode(true);
        }
    }

    /// The player's own items show through the open window's lower slots, so the overlay covers them too.
    private void onSetPlayerInventory(@NotNull PacketSendEvent event, @NotNull UUID player) {
        PlayerOverlay overlay = overlays.get(player);
        if (overlay == null || !windows.containsKey(player)) {
            return;
        }
        WrapperPlayServerSetPlayerInventory packet = new WrapperPlayServerSetPlayerInventory(event);
        int cell = PlayerOverlay.cellOfInventorySlot(packet.getSlot());
        if (cell >= 0) {
            packet.setStack(overlay.at(cell));
            event.markForReEncode(true);
        }
    }

    private void resync(@NotNull Player viewer) {
        viewer.getScheduler().runDelayed(host, task -> viewer.updateInventory(), null, RESYNC_DELAY_TICKS);
    }

    private static void inWindowOrder(@NotNull User user, @NotNull Runnable task) {
        ChannelHelper.runInEventLoop(user.getChannel(), task);
    }

    private record CloseHold(@NotNull BooleanSupplier holding, @NotNull Runnable held) {

        private CloseHold {
            Objects.requireNonNull(holding, "holding");
            Objects.requireNonNull(held, "held");
        }
    }
}
