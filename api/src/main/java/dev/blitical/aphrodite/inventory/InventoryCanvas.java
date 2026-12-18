package dev.blitical.aphrodite.inventory;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.inventory.flow.ScreenNavigator;
import dev.blitical.aphrodite.inventory.menu.MenuControls;
import dev.blitical.aphrodite.inventory.menu.MenuKind;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/// The [Canvas] of an inventory screen, given to the setup of an [InventoryScreen].
///
/// - It is as wide and tall as the screen's [MenuKind]. Slot numbers count from the top-left, row by row, like
///   Bukkit's.
/// - **The setup runs once per viewer**, so state created on it belongs to that viewer. Signals created outside the
///   setup are shared by every viewer.
public interface InventoryCanvas extends Canvas<ItemCell>, ScreenNavigator {

    /// Which window this screen shows.
    @NotNull MenuKind<?> kind();

    /// The extra controls of this screen's window.
    ///
    /// @throws IllegalArgumentException if `kind` is not this screen's [#kind()]
    <M extends MenuControls> @NotNull M controls(@NotNull MenuKind<M> kind);

    /// Places `element` in slot `index` with `z` 0.
    ///
    /// @throws IllegalArgumentException if the slot is outside this screen
    /// @throws IllegalStateException if called from another thread
    @NotNull LayerHandle slot(int index, @NotNull Element<ItemCell> element);

    /// Places `element` in slot `index` on layer `z`.
    ///
    /// @throws IllegalArgumentException if the slot is outside this screen
    /// @throws IllegalStateException if called from another thread
    @NotNull LayerHandle slot(int index, @NotNull Element<ItemCell> element, int z);

    /// Runs `fallback` for events of `type` that **no handler consumed**.
    ///
    /// - It is the last stop, so it returns nothing.
    /// - Setting one again for the same `type` replaces it.
    /// - Bridged events, like Bukkit's, reach the fallback even when no handler listens. It runs at most once per
    ///   event, after the handlers at the default priority passed.
    /// - Without a fallback, clicks are simply cancelled and other events are dropped.
    ///
    /// ```java
    /// ui.onUnhandled(InventoryClick.class, click -> {
    ///     if (click.area() == ClickArea.PLAYER) {
    ///         click.allowVanilla();
    ///     }
    /// });
    /// ```
    ///
    /// @throws IllegalStateException if called from another thread
    <E> void onUnhandled(@NotNull Class<E> type, @NotNull Consumer<? super E> fallback);

    /// Makes the window title **follow `title`**, replacing the screen's fixed title.
    ///
    /// - Changing the title reopens the window with the same items, which keeps the mouse where it is. Inside an event
    ///   handler of this screen it happens on the next tick, like [#close()].
    /// - Calling it again replaces the previous title signal.
    ///
    /// ```java
    /// Flash<Component> result = ui.flash(60);
    /// ui.title(ui.computed(() -> result.get().orElse(Component.text("Tic Tac Toe"))));
    /// ```
    ///
    /// @throws IllegalStateException if called from another thread
    void title(@NotNull Signal<Component> title);

    /// The **player's own inventory below the screen**, as a canvas this screen draws over. **Needs PacketEvents.**
    ///
    /// - It is 9 wide and 4 tall: the three main rows, then the hotbar as the bottom row.
    /// - **Once asked for, the player sees only what this canvas draws there**, and empty cells elsewhere. Their real
    ///   items come back when the screen's window goes away.
    /// - Clicks there go to what is drawn, and never move the player's items. Dragging across it is refused.
    /// - The player's items stay safe on the server the whole time.
    ///
    /// ```java
    /// Canvas<ItemCell> below = ui.lowerInventory();
    /// below.set(4, 3, Item.of(closeButton).onClick(click -> ui.close()));
    /// ```
    ///
    /// @throws IllegalStateException if PacketEvents is missing
    @NotNull Canvas<ItemCell> lowerInventory();

    /// Whether the player can close this screen themselves. **Not closable?** Escape opens it again right away, and
    /// the screen hears a [dev.blitical.aphrodite.event.lifecycle.ScreenCloseBlockedEvent].
    ///
    /// - [#close()], [#back()] and other navigation always work, so buttons can still close it.
    /// - Leaving the server, dying, teleporting and shutting down always close it.
    /// - Players with the `aphrodite.bypass.lock` permission can always close it.
    /// - Calling it again replaces the previous signal. It starts as the screen's
    ///   [options](dev.blitical.aphrodite.inventory.flow.ScreenOptions#closable()) say.
    ///
    /// ```java
    /// ui.closable(ui.computed(() -> accepted.get()));
    /// ```
    ///
    /// @throws IllegalStateException if called from another thread
    void closable(@NotNull Signal<Boolean> closable);

    /// Like [#closable(Signal)], fixed.
    ///
    /// @throws IllegalStateException if called from another thread
    default void closable(boolean closable) {
        closable(Signal.constant(closable));
    }

    /// Closes this screen **as soon as `condition` is `true`**, like when a countdown ends.
    ///
    /// @throws IllegalStateException if called from another thread
    void closeWhen(@NotNull Signal<Boolean> condition);

    /// Closes this screen for its viewer.
    ///
    /// - It closes **right away**, except inside an event handler of this screen, like a click handler. Closing a
    ///   window while the game handles a click on it is unsafe, so there it closes once the handler returns, on the
    ///   next tick.
    /// - Does nothing if the screen is already closed.
    ///
    /// @throws IllegalStateException if called from another thread
    void close();
}
