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

    /// The most stonecutter options a client can pick, because it sends the picked index as a signed byte.
    int MAX_STONECUTTER_OPTIONS = 128;

    /// Sends `viewer` a stonecutter recipe list of only `options`, all for input items of type `input`. At most
    /// [#MAX_STONECUTTER_OPTIONS] are given. Viewer's thread only.
    ///
    /// @return `false` if nothing was sent, like when the viewer's real recipes are unknown and couldn't be put back
    boolean showStonecutterOptions(@NotNull Player viewer, @NotNull Material input, @NotNull List<ItemStack> options);

    /// Sends `viewer` the server's real stonecutter recipes again, if they are known. Viewer's thread only.
    void restoreStonecutterRecipes(@NotNull Player viewer);

    /// Runs `action` with each button `viewer` clicks in their open window, **on a network thread**, instead of
    /// letting the server handle the click. Close the result to stop.
    @NotNull Hook onMenuButton(@NotNull Player viewer, @NotNull IntConsumer action);

    /// One registration with [PacketHooks]. Closing twice does nothing.
    @FunctionalInterface
    interface Hook extends AutoCloseable {

        @Override
        void close();
    }
}
