package dev.blitical.aphrodite.inventory.menu;

import java.util.function.Consumer;
import org.bukkit.block.banner.PatternType;
import org.jetbrains.annotations.NotNull;

/// The controls of [MenuKind#LOOM].
///
/// **The pattern list comes from the game**: it only appears while [MenuSlots.Loom#BANNER] holds a banner and
/// [MenuSlots.Loom#DYE] holds a dye, and it shows real banner patterns.
public interface LoomMenu extends MenuControls {

    /// Runs `action` on the viewer's thread when the player **picks a pattern**.
    ///
    /// @throws IllegalStateException if called from another thread
    void onSelect(@NotNull Consumer<? super PatternType> action);
}
