package dev.blitical.aphrodite.inventory.menu.interactive;

import dev.blitical.aphrodite.inventory.menu.MenuControls;
import dev.blitical.aphrodite.reactive.MutableSignal;
import org.jetbrains.annotations.NotNull;

/// The controls of [dev.blitical.aphrodite.inventory.menu.MenuKind#LECTERN]: **a book with pages to turn**.
///
/// The book is the item in [dev.blitical.aphrodite.inventory.menu.MenuSlots.Lectern#BOOK]. It must be a written or
/// writable book, or the window shows nothing.
///
/// ```java
/// InventoryScreen.of(MenuKind.LECTERN, Component.text("Rules"), (ui, lectern) -> {
///     MutableSignal<Integer> page = ui.signal(0);
///     ui.slot(MenuSlots.Lectern.BOOK, Item.of(rulesBook));
///     lectern.page(page);
///     lectern.onTakeBook(() -> acceptRules(ui.viewer()));
/// });
/// ```
public interface LecternMenu extends MenuControls {

    /// Keeps the open page and `page` **in sync both ways**, counting from 0.
    ///
    /// Turning a page sets `page`, and setting `page` turns to it.
    ///
    /// @throws IllegalStateException if called from another thread
    void page(@NotNull MutableSignal<Integer> page);

    /// Runs `action` on the viewer's thread when the player clicks **Take Book**. The book stays where it is.
    ///
    /// The button only shows for players who may build, so not in adventure mode.
    ///
    /// @throws IllegalStateException if called from another thread
    void onTakeBook(@NotNull Runnable action);
}
