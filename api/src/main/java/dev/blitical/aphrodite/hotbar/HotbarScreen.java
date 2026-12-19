package dev.blitical.aphrodite.hotbar;

import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.Screen;
import java.util.Objects;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// A reusable screen **drawn on the player's hotbar**, like a lobby's server picker. Needs PacketEvents.
///
/// - The player keeps their real items: the hotbar is drawn over them, and they are back once it closes.
/// - While it is open, the real hotbar is **locked**: its items can't be used, moved, dropped or swapped.
/// - Opening a window, like an inventory screen, hides it until the window closes.
/// - It closes when the player dies or leaves, when another hotbar screen opens, or with [HotbarCanvas#close()].
///
/// ```java
/// HotbarScreen lobby = HotbarScreen.of(ui -> {
///     ui.slot(0, Item.of(compass).with(Item.onUse(use -> SERVERS.open(use.viewer()))));
///     ui.slot(8, Item.of(bed).with(Item.onUse(use -> ui.close())));
/// });
/// lobby.open(player);
/// ```
///
/// @param setup fills the hotbar, once per viewer
public record HotbarScreen(@NotNull Consumer<? super HotbarCanvas> setup) implements Screen {

    public HotbarScreen {
        Objects.requireNonNull(setup, "setup");
    }

    public static @NotNull HotbarScreen of(@NotNull Consumer<? super HotbarCanvas> setup) {
        return new HotbarScreen(setup);
    }

    /// @throws IllegalStateException if Aphrodite isn't running, or PacketEvents is missing
    @Override
    public void open(@NotNull Player viewer) {
        AphroditeProvider.get().hotbars().open(this, viewer);
    }
}
