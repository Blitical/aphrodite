package dev.blitical.aphrodite.core.inventory;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent;
import dev.blitical.aphrodite.core.inventory.input.PendingInputs;
import dev.blitical.aphrodite.core.inventory.window.MapIds;
import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import io.papermc.paper.event.packet.UncheckedSignChangeEvent;
import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.event.player.PlayerChangeBeaconEffectEvent;
import io.papermc.paper.event.player.PlayerLecternPageChangeEvent;
import io.papermc.paper.event.player.PlayerLoomPatternSelectEvent;
import io.papermc.paper.event.player.PlayerStonecutterRecipeSelectEvent;
import java.util.Objects;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.inventory.TradeSelectEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTakeLecternBookEvent;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Routes Paper's inventory events to the session showing the window.
///
/// - Clicks, drags and closes go to every screen.
/// - **Clicks and drags are bracketed** from the first listener to the last, so a change of window asked for by any
///   plugin while Paper handles them waits for the next tick.
/// - **Recipe book clicks are cancelled**: the game would first hand the grid's items to the player.
/// - **Result events** let a screen put back the result its window computed by itself.
/// - The other events belong to one kind of window, like a lectern page turn, and go to that window's controls.
///   Paper registers listeners per event class, so subclasses with their own handler list get their own method.
final class InventoryListener implements Listener {

    private final @NotNull ScreenGuard<InventorySession> guard;
    private final @NotNull SessionIndex index;
    private final @NotNull PendingInputs inputs;
    private final @NotNull MapIds mapIds;

    InventoryListener(@NotNull ScreenGuard<InventorySession> guard, @NotNull SessionIndex index,
            @NotNull PendingInputs inputs, @NotNull MapIds mapIds) {
        this.guard = Objects.requireNonNull(guard, "guard");
        this.index = Objects.requireNonNull(index, "index");
        this.inputs = Objects.requireNonNull(inputs, "inputs");
        this.mapIds = Objects.requireNonNull(mapIds, "mapIds");
    }

    /// First, so no other plugin acts on a sign that only exists for the question.
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSignAnswer(@NotNull UncheckedSignChangeEvent event) {
        inputs.handleSign(event);
    }

    /// First, so the answer never reaches chat or other plugins.
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChatAnswer(@NotNull AsyncChatEvent event) {
        inputs.handleChat(event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void beforeClick(@NotNull InventoryClickEvent event) {
        if (index.find(event.getWhoClicked(), event.getView()) instanceof InventorySession session) {
            session.enterGameEvent();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void afterClick(@NotNull InventoryClickEvent event) {
        if (index.find(event.getWhoClicked(), event.getView()) instanceof InventorySession session) {
            session.exitGameEvent();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void beforeDrag(@NotNull InventoryDragEvent event) {
        if (index.find(event.getWhoClicked(), event.getView()) instanceof InventorySession session) {
            session.enterGameEvent();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void afterDrag(@NotNull InventoryDragEvent event) {
        if (index.find(event.getWhoClicked(), event.getView()) instanceof InventorySession session) {
            session.exitGameEvent();
        }
    }

    @EventHandler
    public void onClick(@NotNull InventoryClickEvent event) {
        if (index.find(event.getWhoClicked(), event.getView()) instanceof InventorySession session) {
            if (guard.denies(session)) {
                event.setCancelled(true);
            } else {
                session.handleClick(event);
            }
        }
    }

    @EventHandler
    public void onDrag(@NotNull InventoryDragEvent event) {
        if (index.find(event.getWhoClicked(), event.getView()) instanceof InventorySession session) {
            if (guard.denies(session)) {
                event.setCancelled(true);
            } else {
                session.handleDrag(event);
            }
        }
    }

    /// Last, so the screen's own close handlers and other plugins still find the screen open.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(@NotNull InventoryCloseEvent event) {
        if (index.find(event.getPlayer(), event.getView()) instanceof InventorySession session) {
            boolean ended = false;
            try {
                ended = session.handleClose(CloseReasons.of(event.getReason()));
            } finally {
                if (ended || session.isClosed()) {
                    index.remove(session);
                    guard.release(session);
                }
            }
        }
    }

    /// A screen waiting for typed text has no window the game could close, so whatever would close one ends it here.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(@NotNull InventoryOpenEvent event) {
        endInputs(event.getPlayer(), CloseReason.OPENED_OTHER);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(@NotNull PlayerDeathEvent event) {
        if (!event.isCancelled()) {
            endInputs(event.getPlayer(), CloseReason.DEATH);
        }
    }

    /// Only a world change ends it: the fake sign and the question belong to the world it was asked in. Paper also
    /// fires this for the respawn after the end credits, which no teleport event announces.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(@NotNull PlayerChangedWorldEvent event) {
        endInputs(event.getPlayer(), CloseReason.TELEPORT);
    }

        /// A locked screen waiting a tick to open again has no window the game could close, so it ends here.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        inputs.forget(event.getPlayer().getUniqueId());
        mapIds.forget(event.getPlayer().getUniqueId());
        for (InventorySession session : index.waitingFor(event.getPlayer())) {
            if (session.endWaiting(CloseReason.DISCONNECT)) {
                index.remove(session);
                guard.release(session);
            }
        }
    }

    private void endInputs(@NotNull HumanEntity player, @NotNull CloseReason reason) {
        for (InventorySession session : index.waitingFor(player)) {
            if (session.endInput(reason)) {
                index.remove(session);
                guard.release(session);
            }
        }
    }

    @EventHandler
    public void onPrepareCraft(@NotNull PrepareItemCraftEvent event) {
        if (find(event.getView()) instanceof InventorySession session) {
            session.handlePrepare(event);
        }
    }

    @EventHandler
    public void onPrepareResult(@NotNull PrepareResultEvent event) {
        prepare(event);
    }

    @EventHandler
    public void onPrepareAnvil(@NotNull PrepareAnvilEvent event) {
        prepare(event);
    }

    @EventHandler
    public void onPrepareGrindstone(@NotNull PrepareGrindstoneEvent event) {
        prepare(event);
    }

    @EventHandler
    public void onPrepareSmithing(@NotNull PrepareSmithingEvent event) {
        prepare(event);
    }

    @EventHandler
    public void onTradeSelect(@NotNull TradeSelectEvent event) {
        forward(event.getWhoClicked(), event);
    }

    @EventHandler
    public void onLecternPage(@NotNull PlayerLecternPageChangeEvent event) {
        forward(event.getPlayer(), event);
    }

    @EventHandler
    public void onTakeLecternBook(@NotNull PlayerTakeLecternBookEvent event) {
        forward(event.getPlayer(), event);
    }

    @EventHandler
    public void onStonecutterSelect(@NotNull PlayerStonecutterRecipeSelectEvent event) {
        forward(event.getPlayer(), event);
    }

    @EventHandler
    public void onLoomSelect(@NotNull PlayerLoomPatternSelectEvent event) {
        forward(event.getPlayer(), event);
    }

    @EventHandler
    public void onEnchant(@NotNull EnchantItemEvent event) {
        if (find(event.getView()) instanceof InventorySession session) {
            event.setCancelled(true);
            session.handleMenuEvent(event);
        }
    }

    /// The screen owns its slots, so the game never fills them from the recipe book. The screen hears the click.
    @EventHandler
    public void onRecipeBookClick(@NotNull PlayerRecipeBookClickEvent event) {
        InventorySession session = index.find(event.getPlayer());
        if (session != null) {
            event.setCancelled(true);
            session.handleRecipeBookClick(event.getRecipe(), event.isMakeAll());
        }
    }

    @EventHandler
    public void onPrepareEnchant(@NotNull PrepareItemEnchantEvent event) {
        if (find(event.getView()) instanceof InventorySession session) {
            session.handleMenuEvent(event);
        }
    }

    @EventHandler
    public void onBeaconEffect(@NotNull PlayerChangeBeaconEffectEvent event) {
        if (index.find(event.getPlayer()) instanceof InventorySession session) {
            event.setCancelled(true);
            session.handleMenuEvent(event);
        }
    }

    private void prepare(@NotNull PrepareResultEvent event) {
        if (find(event.getView()) instanceof InventorySession session) {
            session.handlePrepare(event);
        }
    }

    private void forward(@NotNull HumanEntity viewer, @NotNull Event event) {
        if (index.find(viewer) instanceof InventorySession session) {
            session.handleMenuEvent(event);
        }
    }

    private @Nullable InventorySession find(@NotNull InventoryView view) {
        return index.find(view.getPlayer(), view);
    }
}
