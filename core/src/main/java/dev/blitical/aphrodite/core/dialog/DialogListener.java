package dev.blitical.aphrodite.core.dialog;

import dev.blitical.aphrodite.core.dialog.PaperDialogFactory.ButtonKey;
import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

/// Hears dialog clicks, and **everything that takes a dialog off the screen** without the game saying so.
final class DialogListener implements Listener {

    private final @NotNull PaperDialogs dialogs;

    DialogListener(@NotNull PaperDialogs dialogs) {
        this.dialogs = Objects.requireNonNull(dialogs, "dialogs");
    }

    @EventHandler
    public void onClick(@NotNull PlayerCustomClickEvent event) {
        ButtonKey key = PaperDialogFactory.parse(event.getIdentifier());
        if (key != null && event.getCommonConnection() instanceof PlayerGameConnection connection) {
            dialogs.clicked(connection.getPlayer(), key, event.getDialogResponseView());
        }
    }

    /// A window replaces the dialog on the game's side.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(@NotNull InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {
            dialogs.displaced(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(@NotNull PlayerDeathEvent event) {
        dialogs.closeNow(event.getPlayer(), CloseReason.DEATH);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(@NotNull PlayerChangedWorldEvent event) {
        dialogs.closeNow(event.getPlayer(), CloseReason.TELEPORT);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        dialogs.closeNow(event.getPlayer(), CloseReason.DISCONNECT);
    }
}
