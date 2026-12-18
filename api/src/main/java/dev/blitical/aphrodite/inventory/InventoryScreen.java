package dev.blitical.aphrodite.inventory;

import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.Screen;
import dev.blitical.aphrodite.inventory.menu.MenuControls;
import dev.blitical.aphrodite.inventory.menu.MenuKind;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// A reusable inventory [Screen]. **Create it once, open it for as many players as you like.**
///
/// - Each [#open(Player)] gives that viewer their own inventory and runs `setup` for them.
/// - The screen closes, and everything created for it stops, when the viewer closes it, opens something else or logs
///   out.
///
/// ```java
/// InventoryScreen counter = InventoryScreen.chest(3, Component.text("Counter"), ui -> {
///     MutableSignal<Integer> clicks = ui.signal(0);
///     ui.slot(13, Item.of(ui.computed(() -> counterIcon(clicks.get())))
///             .with(Item.onClick(click -> clicks.update(count -> count + 1))));
/// });
/// counter.open(player);
/// ```
///
/// @param kind which window it opens
/// @param title the window title, until the setup sets a live one with `InventoryCanvas.title`
/// @param setup fills the screen, once per viewer
public record InventoryScreen(@NotNull MenuKind<?> kind, @NotNull Component title,
        @NotNull Consumer<? super InventoryCanvas> setup) implements Screen {

    public InventoryScreen {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(setup, "setup");
    }

    /// A chest-style screen with `rows` rows of 9 slots.
    ///
    /// @throws IllegalArgumentException if `rows` is not between 1 and 6
    public static @NotNull InventoryScreen chest(int rows, @NotNull Component title,
            @NotNull Consumer<? super InventoryCanvas> setup) {
        return new InventoryScreen(MenuKind.chest(rows), title, setup);
    }

    /// A 3 by 3 dropper screen.
    public static @NotNull InventoryScreen dropper(@NotNull Component title,
            @NotNull Consumer<? super InventoryCanvas> setup) {
        return new InventoryScreen(MenuKind.DROPPER, title, setup);
    }

    /// A 5 by 1 hopper screen.
    public static @NotNull InventoryScreen hopper(@NotNull Component title,
            @NotNull Consumer<? super InventoryCanvas> setup) {
        return new InventoryScreen(MenuKind.HOPPER, title, setup);
    }

    /// A screen opening any `kind` of window, when you don't need its controls.
    ///
    /// ```java
    /// InventoryScreen.of(MenuKind.GRINDSTONE, Component.text("Salvage"), ui -> {
    ///     ui.slot(MenuSlots.Grindstone.TOP, Item.of(sword));
    ///     ui.slot(MenuSlots.Grindstone.RESULT, Item.of(scrap));
    /// });
    /// ```
    public static @NotNull InventoryScreen of(@NotNull MenuKind<?> kind, @NotNull Component title,
            @NotNull Consumer<? super InventoryCanvas> setup) {
        return new InventoryScreen(kind, title, setup);
    }

    /// A screen opening `kind`, whose setup also gets **the window's controls**.
    ///
    /// ```java
    /// InventoryScreen.of(MenuKind.FURNACE, Component.text("Upgrading..."), (ui, furnace) -> {
    ///     furnace.cooking(progress);
    /// });
    /// ```
    public static <M extends MenuControls> @NotNull InventoryScreen of(@NotNull MenuKind<M> kind,
            @NotNull Component title, @NotNull BiConsumer<? super InventoryCanvas, ? super M> setup) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(setup, "setup");
        return new InventoryScreen(kind, title, ui -> setup.accept(ui, ui.controls(kind)));
    }

    @Override
    public void open(@NotNull Player viewer) {
        AphroditeProvider.get().screens().open(this, viewer);
    }
}
