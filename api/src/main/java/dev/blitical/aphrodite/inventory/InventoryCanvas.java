package dev.blitical.aphrodite.inventory;

import dev.blitical.aphrodite.element.Element;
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
public interface InventoryCanvas extends Canvas<ItemCell> {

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
