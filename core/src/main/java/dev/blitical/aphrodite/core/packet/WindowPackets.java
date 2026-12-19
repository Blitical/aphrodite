package dev.blitical.aphrodite.core.packet;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.netty.channel.ChannelHelper;
import com.github.retrooper.packetevents.protocol.item.HashedStack;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Everything about **the window each client shows**: which one it is, and the [BoundWindow]s working on it.
///
/// - Tracking and rewriting run on each player's network thread, in the order packets leave.
/// - **A screen stages its [BoundWindow] before opening its window**, and the open packet that leaves next binds it to
///   that window's id. So nothing aimed at one window ever lands on another, even while windows switch.
/// - Packets about a window are sent from the network thread too, queued behind everything already on its way.
final class WindowPackets {

    private final @NotNull Map<UUID, TrackedWindow> windows = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, StaleClicks> clicks = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, BoundWindow> staged = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, BoundWindow> bound = new ConcurrentHashMap<>();

    /// The window `player`'s client shows, or null if none or unknown.
    @Nullable TrackedWindow window(@NotNull UUID player) {
        return windows.get(player);
    }

    /// Records what the client shows now. **Network thread.**
    void track(@NotNull UUID player, @NotNull TrackedWindow window) {
        windows.put(player, window);
    }

    boolean isBound(@NotNull UUID player, @NotNull BoundWindow window) {
        return bound.get(player) == window;
    }

    /// Stages packet work for the next window `player` opens, replacing any staged before.
    @NotNull BoundWindow expect(@NotNull User user, @NotNull UUID player) {
        BoundWindow window = new BoundWindow(this, user, player);
        BoundWindow replaced = staged.put(player, window);
        if (replaced != null) {
            replaced.close();
        }
        return window;
    }

    void forgetWindow(@NotNull UUID player, @NotNull BoundWindow window) {
        staged.remove(player, window);
        bound.remove(player, window);
    }

    boolean clickedStale(@NotNull UUID player, int containerId, int rawSlot) {
        StaleClicks recent = clicks.get(player);
        return containerId >= 0 && recent != null && recent.take(containerId, rawSlot);
    }

    void onSend(@NotNull PacketSendEvent event, @NotNull UUID player) {
        PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Server.OPEN_WINDOW) {
            onOpen(event, player);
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
            redrawClicked(event.getUser(), player, packet);
            // Drag steps fire no click event of their own.
            if (packet.getWindowClickType() == WrapperPlayClientClickWindow.WindowClickType.QUICK_CRAFT) {
                return;
            }
            TrackedWindow window = windows.get(player);
            boolean stale = window != null && packet.getWindowId() == window.containerId()
                    && packet.getStateId().map(state -> state != window.stateId()).orElse(false);
            clicks.computeIfAbsent(player, ignored -> new StaleClicks())
                    .add(packet.getWindowId(), packet.getSlot(), stale);
        } else if (type == PacketType.Play.Client.CLOSE_WINDOW) {
            onClientClose(event, player);
        }
    }

    void forget(@NotNull UUID player) {
        windows.remove(player);
        clicks.remove(player);
        staged.remove(player);
        bound.remove(player);
    }

    static void inWindowOrder(@NotNull User user, @NotNull Runnable task) {
        // Always queued, even on the network thread, so it runs after the packet being sent right now.
        ChannelHelper.runInEventLoop(user.getChannel(), task);
    }

    private void onOpen(@NotNull PacketSendEvent event, @NotNull UUID player) {
        WrapperPlayServerOpenWindow packet = new WrapperPlayServerOpenWindow(event);
        bound.remove(player);
        BoundWindow window = staged.remove(player);
        Component title = packet.getTitle();
        if (window != null && !window.isClosed()) {
            Component wanted = window.bind(packet.getContainerId(), packet.getType());
            if (wanted != null) {
                packet.setTitle(wanted);
                event.markForReEncode(true);
                title = wanted;
            }
            bound.put(player, window);
            inWindowOrder(event.getUser(), window::opened);
        }
        windows.put(player, new TrackedWindow(packet.getContainerId(), packet.getType(), title, 0));
    }

    /// The client already shows what it expects the click to do, and the server only corrects slots where its real
    /// items differ from that. So the drawn-over slots a click touched are drawn again, or the player's real items
    /// would show through. **Network thread.**
    private void redrawClicked(@NotNull User user, @NotNull UUID player,
            @NotNull WrapperPlayClientClickWindow packet) {
        BoundWindow window = bound.get(player);
        OverlayCells cells = window == null ? null : window.overlayCells();
        if (cells == null || packet.getWindowId() != window.containerId()) {
            return;
        }
        long touched = cellBit(cells, packet.getSlot());
        Map<Integer, Optional<HashedStack>> changed = packet.getHashedSlots();
        if (changed != null) {
            for (int rawSlot : changed.keySet()) {
                touched |= cellBit(cells, rawSlot);
            }
        }
        if (touched == 0) {
            return;
        }
        long redrawn = touched;
        // Whatever the server answers about these slots is drawn over too, so the order doesn't matter.
        inWindowOrder(user, () -> {
            TrackedWindow shown = windows.get(player);
            if (!window.isActive() || shown == null) {
                return;
            }
            for (long left = redrawn; left != 0; left &= left - 1) {
                int cell = Long.numberOfTrailingZeros(left);
                user.sendPacketSilently(new WrapperPlayServerSetSlot(shown.containerId(), shown.stateId(),
                        cells.rawSlot(cell), cells.at(cell)));
            }
        });
    }

    private static long cellBit(@NotNull OverlayCells cells, int rawSlot) {
        int cell = cells.cellOfRawSlot(rawSlot);
        return cell < 0 ? 0 : 1L << cell;
    }

    private void onClientClose(@NotNull PacketReceiveEvent event, @NotNull UUID player) {
        TrackedWindow window = windows.get(player);
        if (window == null) {
            return;
        }
        if (new WrapperPlayClientCloseWindow(event).getWindowId() != window.containerId()) {
            // Closing a window that was already replaced. Paper would close the new one instead.
            event.setCancelled(true);
            return;
        }
        BoundWindow held = bound.get(player);
        if (held != null && held.isActive() && held.holds()) {
            // The server never hears of it. The client gets the same window back, and the screen refills it.
            event.setCancelled(true);
            held.replay();
            held.whenHeld();
            return;
        }
        windowClosed(player);
    }

    private void windowClosed(@NotNull UUID player) {
        windows.remove(player);
        bound.remove(player);
    }

    private void onWindowItems(@NotNull PacketSendEvent event, @NotNull UUID player) {
        WrapperPlayServerWindowItems packet = new WrapperPlayServerWindowItems(event);
        TrackedWindow window = windows.get(player);
        if (window == null || packet.getWindowId() != window.containerId()) {
            return;
        }
        windows.put(player, window.withStateId(packet.getStateId()));
        OverlayCells cells = activeOverlay(player);
        if (cells == null) {
            return;
        }
        List<ItemStack> items = new ArrayList<>(packet.getItems());
        for (int cell = 0; cell < OverlayCells.CELLS; cell++) {
            int rawSlot = cells.rawSlot(cell);
            if (rawSlot < items.size()) {
                items.set(rawSlot, cells.at(cell));
            }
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
        OverlayCells cells = activeOverlay(player);
        int cell = cells == null ? -1 : cells.cellOfRawSlot(packet.getSlot());
        if (cell >= 0) {
            packet.setItem(cells.at(cell));
            event.markForReEncode(true);
        }
    }

    /// The player's own items show through the window's lower slots, so the overlay covers them too.
    private void onSetPlayerInventory(@NotNull PacketSendEvent event, @NotNull UUID player) {
        OverlayCells cells = activeOverlay(player);
        if (cells == null) {
            return;
        }
        WrapperPlayServerSetPlayerInventory packet = new WrapperPlayServerSetPlayerInventory(event);
        int cell = OverlayCells.cellOfInventorySlot(packet.getSlot());
        if (cell >= 0) {
            packet.setStack(cells.at(cell));
            event.markForReEncode(true);
        }
    }

    private @Nullable OverlayCells activeOverlay(@NotNull UUID player) {
        BoundWindow window = bound.get(player);
        return window != null && window.isActive() ? window.overlayCells() : null;
    }
}
