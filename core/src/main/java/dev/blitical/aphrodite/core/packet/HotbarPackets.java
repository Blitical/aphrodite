package dev.blitical.aphrodite.core.packet;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAnimation;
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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Draws **hotbars over the real ones**, and decides which of the client's inputs belong to them.
///
/// - Every packet carrying a real hotbar item is rewritten while a hotbar draws: the player's own inventory window
///   (id 0), slots 36 to 44, and direct player inventory slots 0 to 8.
/// - **Uses are decided as they arrive.** Right-clicks, entity clicks, drops and hand swaps on a drawing hotbar are
///   kept from the server, so the real items never act, whatever the screen does next. Left-clicks on blocks still
///   reach it, and core cancels the breaking.
/// - One press can send several packets in a client tick, like a click on a block followed by a plain use. Each
///   action counts once per client tick.
/// - Each client's held slot is tracked from both directions, so it is the slot the client showed.
final class HotbarPackets {

    private static final int INVENTORY_WINDOW = 0;
    private static final int FIRST_HOTBAR_RAW_SLOT = 36;

    private final @NotNull Map<UUID, DrawnHotbar> drawn = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, Integer> held = new ConcurrentHashMap<>();
    private final @NotNull Set<UUID> digging = ConcurrentHashMap.newKeySet();

    @NotNull DrawnHotbar draw(@NotNull User user, @NotNull UUID player, int heldSlot,
            @NotNull PacketHooks.HotbarInput input, boolean paused) {
        held.putIfAbsent(player, heldSlot);
        DrawnHotbar hotbar = new DrawnHotbar(this, user, player, input, paused);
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
        digging.remove(player);
    }

    void onSend(@NotNull PacketSendEvent event, @NotNull UUID player) {
        PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Server.HELD_ITEM_CHANGE) {
            heldChanged(player, new WrapperPlayServerHeldItemChange(event).getSlot());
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
            if (packet.getWindowId() == INVENTORY_WINDOW && isHotbarSlot(slot)) {
                packet.setItem(hotbar.sending(slot));
                event.markForReEncode(true);
            }
        } else if (type == PacketType.Play.Server.SET_PLAYER_INVENTORY) {
            WrapperPlayServerSetPlayerInventory packet = new WrapperPlayServerSetPlayerInventory(event);
            if (isHotbarSlot(packet.getSlot())) {
                packet.setStack(hotbar.sending(packet.getSlot()));
                event.markForReEncode(true);
            }
        }
    }

    void onReceive(@NotNull PacketReceiveEvent event, @NotNull UUID player) {
        PacketTypeCommon type = event.getPacketType();
        DrawnHotbar hotbar = drawn.get(player);
        if (type == PacketType.Play.Client.HELD_ITEM_CHANGE) {
            heldChanged(player, new WrapperPlayClientHeldItemChange(event).getSlot());
        } else if (type == PacketType.Play.Client.CLIENT_TICK_END) {
            if (hotbar != null) {
                hotbar.clientTicked();
            }
        } else if (type == PacketType.Play.Client.PLAYER_DIGGING) {
            onDigging(event, player, hotbar);
        } else if (hotbar != null && hotbar.isDrawing()) {
            onUse(event, type, hotbar, held.getOrDefault(player, 0), digging.contains(player));
        }
    }

    private void heldChanged(@NotNull UUID player, int slot) {
        if (!isHotbarSlot(slot)) {
            return;
        }
        held.put(player, slot);
        DrawnHotbar hotbar = drawn.get(player);
        if (hotbar != null) {
            hotbar.heldChanged(slot);
        }
    }

    private void onDigging(@NotNull PacketReceiveEvent event, @NotNull UUID player, @Nullable DrawnHotbar hotbar) {
        DiggingAction action = new WrapperPlayClientPlayerDigging(event).getAction();
        if (action == DiggingAction.CANCELLED_DIGGING || action == DiggingAction.FINISHED_DIGGING) {
            digging.remove(player);
            return;
        }
        if (action == DiggingAction.START_DIGGING) {
            digging.add(player);
        }
        if (hotbar == null || !hotbar.isDrawing()) {
            return;
        }

        int slot = held.getOrDefault(player, 0);
        switch (action) {
            case START_DIGGING -> hotbar.use(slot, HotbarAction.LEFT_CLICK);
            case DROP_ITEM, DROP_ITEM_STACK -> {
                hotbar.swallow(event, -1);
                // The client already took the dropped item out of its slot.
                hotbar.redraw(slot);
                hotbar.use(slot, HotbarAction.DROP);
            }
            case SWAP_ITEM_WITH_OFFHAND -> {
                hotbar.swallow(event, -1);
                hotbar.use(slot, HotbarAction.SWAP_HANDS);
            }
            default -> {
            }
        }
    }

    private static void onUse(@NotNull PacketReceiveEvent event, @NotNull PacketTypeCommon type,
            @NotNull DrawnHotbar hotbar, int slot, boolean digging) {
        if (type == PacketType.Play.Client.USE_ITEM) {
            WrapperPlayClientUseItem packet = new WrapperPlayClientUseItem(event);
            if (packet.getHand() == InteractionHand.MAIN_HAND) {
                hotbar.swallow(event, packet.getSequence());
                hotbar.use(slot, HotbarAction.RIGHT_CLICK);
            }
        } else if (type == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT) {
            WrapperPlayClientPlayerBlockPlacement packet = new WrapperPlayClientPlayerBlockPlacement(event);
            if (packet.getHand() == InteractionHand.MAIN_HAND) {
                hotbar.swallow(event, packet.getSequence());
                hotbar.use(slot, HotbarAction.RIGHT_CLICK);
            }
        } else if (type == PacketType.Play.Client.ATTACK) {
            hotbar.swallow(event, -1);
            hotbar.use(slot, HotbarAction.LEFT_CLICK);
        } else if (type == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
            if (packet.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                hotbar.swallow(event, -1);
                hotbar.use(slot, HotbarAction.LEFT_CLICK);
            } else if (packet.getHand() == InteractionHand.MAIN_HAND) {
                hotbar.swallow(event, -1);
                hotbar.use(slot, HotbarAction.RIGHT_CLICK);
            }
        } else if (type == PacketType.Play.Client.ANIMATION) {
            // A swing alone is a left-click at the air. Swings that follow other presses, or keep breaking a block,
            // are not.
            boolean followsOther = digging || hotbar.usedThisTick(HotbarAction.RIGHT_CLICK)
                    || hotbar.usedThisTick(HotbarAction.DROP) || hotbar.usedThisTick(HotbarAction.SWAP_HANDS);
            if (!followsOther && new WrapperPlayClientAnimation(event).getHand() == InteractionHand.MAIN_HAND) {
                hotbar.use(slot, HotbarAction.LEFT_CLICK);
            }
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
            items.set(FIRST_HOTBAR_RAW_SLOT + slot, hotbar.sending(slot));
        }
        packet.setItems(items);
        event.markForReEncode(true);
    }

    private static boolean isHotbarSlot(int slot) {
        return slot >= 0 && slot < PacketHooks.Hotbar.SLOTS;
    }
}
