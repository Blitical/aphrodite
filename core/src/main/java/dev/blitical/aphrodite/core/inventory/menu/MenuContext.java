package dev.blitical.aphrodite.core.inventory.menu;

import dev.blitical.aphrodite.core.packet.PacketHooks;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Optional;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.Merchant;
import org.jetbrains.annotations.NotNull;

/// What a screen's menu controls may use: **its scope, its window, and the Paper events of that window**.
///
/// Everything runs on the viewer's own thread.
public interface MenuContext {

    /// The player looking at the screen.
    @NotNull Player viewer();

    /// What the screen can do with packets.
    ///
    /// @throws IllegalStateException if PacketEvents is missing, after logging it as severe
    @NotNull PacketHooks packets();

    /// The screen's scope. Effects created on it stop when the screen closes.
    @NotNull Scope scope();

    /// The window as it is now. **Empty until the setup ran**, and replaced when the window reopens, for example for
    /// a new title. Effects reading it push their state again into each new window.
    @NotNull Signal<Optional<InventoryView>> view();

    /// Runs `handler` for each Paper event of `type` about this screen's window, **until the screen closes**.
    ///
    /// Registered inside an effect, it is removed when that effect runs again.
    <E extends Event> void on(@NotNull Class<E> type, @NotNull Consumer<? super E> handler);

    /// Runs `action` after each slot the screen writes, because some windows reset their state when a slot changes.
    void afterSlotChange(@NotNull Runnable action);

    /// The merchant a merchant window shows. Must be called before the window opens.
    void useMerchant(@NotNull Merchant merchant);

    /// Reopens the window with the same items, for state the client only reads when a window opens.
    void reopen();

    /// Puts the rendered result back if the window computed its own outside any event, like a crafter does when the
    /// player's inventory changes.
    void restoreResult();

    /// @throws IllegalStateException if called from another thread than the viewer's
    default void ensureOwnerThread() {
        if (!scope().domain().isOwnerThread()) {
            throw new IllegalStateException("Menu controls can only be used on the viewer's own thread");
        }
    }
}
