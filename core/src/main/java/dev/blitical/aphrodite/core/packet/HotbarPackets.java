package dev.blitical.aphrodite.core.packet;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientHeldItemChange;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerBlockPlacement;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientUseItem;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerHeldItemChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPlayerInventory;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import dev.blitical.aphrodite.hotbar.HotbarAction;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Draws **hotbars over the real ones**, and hears how players use them.
///
/// - Every packet carrying a real hotbar item is rewritten while a hotbar draws: the player's own inventory window
///   (id 0), slots 36 to 44, and direct player inventory slots 0 to 8.
/// - Uses are read from the client's packets, so they are heard even when the real slot underneath is empty. The
///   server still handles those packets with the real items; core cancels what that would do.
/// - Each client's held slot is tracked here, so a use counts for the slot held when it was made.
final class HotbarPackets {

    private static final int INVENTORY_WINDOW = 0;
    private static final int FIRST_HOTBAR_RAW_SLOT = 36;

    private final @NotNull Map<UUID, DrawnHotbar> drawn = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, Integer> held = new ConcurrentHashMap<>();

    @NotNull DrawnHotbar draw(@NotNull User user, @NotNull UUID player, int heldSlot,
            @NotNull PacketHooks.HotbarUses uses) {
        held.put(player, heldSlot);
        DrawnHotbar hotbar = new DrawnHotbar(this, user, player, uses);
        DrawnHotbar replaced = drawn.put(player, hotbar);
        if (replaced != null) {
            replaced.close();
        }
        return hotbar;
    }

    void forget(@NotNull UUID player, @NotNull DrawnHotbar hotbar) {
        drawn.remove(player, hotbar);
    }

    void forget(@NotNull UUID player) {
        drawn.remove(player);
        held.remove(player);
    }

    void onSend(@NotNull PacketSendEvent event, @NotNull UUID player) {
        PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Server.HELD_ITEM_CHANGE) {
            held.put(player, new WrapperPlayServerHeldItemChange(event).getSlot());
            return;
        }
        DrawnHotbar hotbar = drawing(player);
        if (hotbar == null) {
            return;
        }
        if (type == PacketType.Play.Server.WINDOW_ITEMS) {
            onWindowItems(event, hotbar);
        } else if (type == PacketType.Play.Server.SET_SLOT) {
            WrapperPlayServerSetSlot packet = new WrapperPlayServerSetSlot(event);
            int slot = packet.getSlot() - FIRST_HOTBAR_RAW_SLOT;
            if (packet.getWindowId() == INVENTORY_WINDOW && slot >= 0 && slot < PacketHooks.Hotbar.SLOTS) {
                packet.setItem(hotbar.at(slot));
                event.markForReEncode(true);
            }
        } else if (type == PacketType.Play.Server.SET_PLAYER_INVENTORY) {
            WrapperPlayServerSetPlayerInventory packet = new WrapperPlayServerSetPlayerInventory(event);
            int slot = packet.getSlot();
            if (slot >= 0 && slot < PacketHooks.Hotbar.SLOTS) {
                packet.setStack(hotbar.at(slot));
                event.markForReEncode(true);
            }
        }
    }

    void onReceive(@NotNull PacketReceiveEvent event, @NotNull UUID player) {
        PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Client.HELD_ITEM_CHANGE) {
            held.put(player, new WrapperPlayClientHeldItemChange(event).getSlot());
            return;
        }
        DrawnHotbar hotbar = drawing(player);
        HotbarAction action = hotbar == null ? null : actionOf(event, type);
        if (action != null) {
            hotbar.used(held.getOrDefault(player, 0), action);
        }
    }

    private @Nullable DrawnHotbar drawing(@NotNull UUID player) {
        DrawnHotbar hotbar = drawn.get(player);
        return hotbar != null && hotbar.isDrawing() ? hotbar : null;
    }

    private static void onWindowItems(@NotNull PacketSendEvent event, @NotNull DrawnHotbar hotbar) {
        WrapperPlayServerWindowItems packet = new WrapperPlayServerWindowItems(event);
        if (packet.getWindowId() != INVENTORY_WINDOW) {
            return;
        }
        List<ItemStack> items = new ArrayList<>(packet.getItems());
        if (items.size() < FIRST_HOTBAR_RAW_SLOT + PacketHooks.Hotbar.SLOTS) {
            return;
        }
        for (int slot = 0; slot < PacketHooks.Hotbar.SLOTS; slot++) {
            items.set(FIRST_HOTBAR_RAW_SLOT + slot, hotbar.at(slot));
        }
        packet.setItems(items);
        event.markForReEncode(true);
    }

    /// Clicking a block or an entity also sends a plain use, so one right-click can be heard twice. Core keeps one.
    private static @Nullable HotbarAction actionOf(@NotNull PacketReceiveEvent event, @NotNull PacketTypeCommon type) {
        if (type == PacketType.Play.Client.USE_ITEM) {
            return new WrapperPlayClientUseItem(event).getHand() == InteractionHand.MAIN_HAND
                    ? HotbarAction.RIGHT_CLICK : null;
        }
        if (type == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT) {
            return new WrapperPlayClientPlayerBlockPlacement(event).getHand() == InteractionHand.MAIN_HAND
                    ? HotbarAction.RIGHT_CLICK : null;
        }
        if (type == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
            if (packet.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                return HotbarAction.LEFT_CLICK;
            }
            return packet.getHand() == InteractionHand.MAIN_HAND ? HotbarAction.RIGHT_CLICK : null;
        }
        if (type == PacketType.Play.Client.PLAYER_DIGGING) {
            DiggingAction digging = new WrapperPlayClientPlayerDigging(event).getAction();
            return switch (digging) {
                case DROP_ITEM, DROP_ITEM_STACK -> HotbarAction.DROP;
                case SWAP_ITEM_WITH_OFFHAND -> HotbarAction.SWAP_HANDS;
                default -> null;
            };
        }
        return null;
    }
}
