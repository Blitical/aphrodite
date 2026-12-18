package dev.blitical.aphrodite.core.packet;

import java.util.List;
import java.util.function.IntConsumer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// What Aphrodite does with packets, **without exposing PacketEvents** to the rest of core.
///
/// Get it from [PacketFeatures#require()], which fails if PacketEvents is missing.
public interface PacketHooks {

    /// Sends `viewer` a stonecutter recipe list of only `options`, all for input items of type `input`. Viewer's
    /// thread only.
    void showStonecutterOptions(@NotNull Player viewer, @NotNull Material input, @NotNull List<ItemStack> options);

    /// Sends `viewer` the server's real stonecutter recipes again. Viewer's thread only.
    void restoreStonecutterRecipes(@NotNull Player viewer);

    /// Runs `action` with each window button `viewer` clicks, **on a network thread**, instead of letting the server
    /// handle the click. Close the result to stop.
    @NotNull Hook onMenuButton(@NotNull Player viewer, @NotNull IntConsumer action);

    /// One registration with [PacketHooks]. Closing twice does nothing.
    @FunctionalInterface
    interface Hook extends AutoCloseable {

        @Override
        void close();
    }
}
