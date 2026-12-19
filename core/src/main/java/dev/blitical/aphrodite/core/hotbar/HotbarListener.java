package dev.blitical.aphrodite.core.hotbar;

import com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent;
import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import dev.blitical.aphrodite.hotbar.HotbarCanvas;
import dev.blitical.aphrodite.inventory.ItemIds;
import io.papermc.paper.event.player.PlayerPickItemEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// **Locks the real hotbar** under an open hotbar screen.
///
/// - Uses reach the screen from the client's packets, which keep them from the server. What still gets through,
///   like breaking a block or another hand's item, is cancelled here, so the real items do nothing.
/// - In the player's own inventory, nothing can be moved into, out of or over the hotbar, by clicks, picking blocks
///   or the recipe book.
/// - A window hides the hotbar until it closes. Clicks in a window touch the real items, which it shows.
/// - **A drawn item never becomes real**, even long after its hotbar closed, like from a creative saved hotbar.
final class HotbarListener implements Listener {

    private static final int FIRST_HOTBAR_RAW_SLOT = 36;

    private final @NotNull PaperHotbars hotbars;

    HotbarListener(@NotNull PaperHotbars hotbars) {
        this.hotbars = Objects.requireNonNull(hotbars, "hotbars");
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(@NotNull PlayerInteractEvent event) {
        if (event.getAction() != Action.PHYSICAL && active(event.getPlayer()) != null) {
            event.setUseItemInHand(Event.Result.DENY);
            event.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteractEntity(@NotNull PlayerInteractEntityEvent event) {
        cancelFor(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onAttack(@NotNull PrePlayerAttackEntityEvent event) {
        cancelFor(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPlace(@NotNull BlockPlaceEvent event) {
        cancelFor(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onBreak(@NotNull BlockBreakEvent event) {
        cancelFor(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onConsume(@NotNull PlayerItemConsumeEvent event) {
        cancelFor(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDrop(@NotNull PlayerDropItemEvent event) {
        if (isDrawn(event.getItemDrop().getItemStack())) {
            // Cancelling would put it in the inventory. It is gone instead.
            event.getItemDrop().remove();
            return;
        }
        cancelFor(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPick(@NotNull PlayerPickItemEvent event) {
        cancelFor(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onRecipeBook(@NotNull PlayerRecipeBookClickEvent event) {
        cancelFor(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onSwapHands(@NotNull PlayerSwapHandItemsEvent event) {
        cancelFor(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onClick(@NotNull InventoryClickEvent event) {
        if (isDrawn(event.getCursor()) || isDrawn(event.getCurrentItem())) {
            event.setCancelled(true);
        } else if (event.getWhoClicked() instanceof Player player && active(player) != null && touchesHotbar(event)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDrag(@NotNull InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player && active(player) != null && isOwnInventory(event.getView())
                && event.getRawSlots().stream().anyMatch(HotbarListener::isHotbarRawSlot)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(@NotNull InventoryOpenEvent event) {
        HotbarSession session = event.getPlayer() instanceof Player player ? hotbars.session(player) : null;
        if (session != null) {
            session.pause();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(@NotNull InventoryCloseEvent event) {
        HotbarSession session = event.getPlayer() instanceof Player player ? hotbars.session(player) : null;
        if (session != null) {
            session.resumeSoon();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(@NotNull PlayerDeathEvent event) {
        hotbars.closeNow(event.getPlayer(), CloseReason.DEATH);
    }

    /// Before the inventory listener forgets the player's map ids, so the hotbar's maps are given back first.
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        hotbars.closeNow(event.getPlayer(), CloseReason.DISCONNECT);
    }

    private @Nullable HotbarSession active(@NotNull Player player) {
        HotbarSession session = hotbars.session(player);
        return session != null && session.isActive() ? session : null;
    }

    private void cancelFor(@NotNull Player player, @NotNull Cancellable event) {
        if (active(player) != null) {
            event.setCancelled(true);
        }
    }

    private static boolean touchesHotbar(@NotNull InventoryClickEvent event) {
        if (!isOwnInventory(event.getView())) {
            return false;
        }
        ClickType click = event.getClick();
        InventoryAction action = event.getAction();
        return isHotbarRawSlot(event.getRawSlot()) || click == ClickType.NUMBER_KEY || click == ClickType.SWAP_OFFHAND
                || action == InventoryAction.MOVE_TO_OTHER_INVENTORY || action == InventoryAction.COLLECT_TO_CURSOR;
    }

    /// A drawn item can still end up on the client's cursor or in its saved hotbars, and must never become real.
    private static boolean isDrawn(@Nullable ItemStack item) {
        return ItemIds.read(item) == HotbarSession.DRAWN_MARK;
    }

    private static boolean isOwnInventory(@NotNull InventoryView view) {
        InventoryType type = view.getType();
        return type == InventoryType.CRAFTING || type == InventoryType.CREATIVE;
    }

    private static boolean isHotbarRawSlot(int rawSlot) {
        return rawSlot >= FIRST_HOTBAR_RAW_SLOT && rawSlot < FIRST_HOTBAR_RAW_SLOT + HotbarCanvas.SLOTS;
    }
}
