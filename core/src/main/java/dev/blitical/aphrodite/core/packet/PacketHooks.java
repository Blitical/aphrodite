package dev.blitical.aphrodite.core.packet;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

    /// Shows `title` on `viewer`'s open window **without reopening it**, so the cursor stays put and no close or open
    /// event fires. Send the window's items again right after, since the client empties a window it opens.
    ///
    /// @param title the title as the viewer should read it, already translated
    /// @return `false` if the viewer's window is unknown, like when it opened before the hooks started
    boolean retitle(@NotNull Player viewer, @NotNull Component title);

    /// Whether `viewer`'s click on `rawSlot` was made **before their client got the window's latest slots**. Call it
    /// once for every click Paper reports, in order. Viewer's thread only.
    boolean clickedStale(@NotNull Player viewer, int rawSlot);

    /// While registered and `holding` says so, **closing the open window on the client is undone right there**: the
    /// server never hears of it, and the client gets the same window back. `held` then runs, **on a network thread**,
    /// to send the items again. `holding` also runs on a network thread.
    @NotNull Hook holdClose(@NotNull Player viewer, @NotNull BooleanSupplier holding, @NotNull Runnable held);

    /// Draws over the **lower inventory** of `viewer`'s windows, whose first slot is raw slot `firstRawSlot`, until
    /// closed. The real items come back afterwards.
    @NotNull Overlay overlay(@NotNull Player viewer, int firstRawSlot);

    /// Sends `viewer` a picture for the map with id `mapId`. Any item showing that map shows it.
    ///
    /// @param colors 128 × 128 map colour ids, row by row. **Sent as they are**, so don't change them afterwards.
    void showMap(@NotNull Player viewer, int mapId, byte @NotNull [] colors);

    /// Shows the ghost of a shaped recipe in the crafting grid of `viewer`'s open window, like the recipe book does.
    ///
    /// @param ingredients `width` × `height` items, row by row. Null leaves a cell empty.
    void showGhostRecipe(@NotNull Player viewer, int width, int height, @NotNull List<@Nullable ItemStack> ingredients,
            @NotNull ItemStack result);

    /// What a player's lower inventory shows instead of their items. Closing it brings the real items back.
    interface Overlay extends Hook {

        /// The lower inventory's cells: three rows, then the hotbar.
        int CELLS = 36;

        /// Shows `item` in `cell`, counting the three main rows first, then the hotbar. Null shows nothing.
        void show(int cell, @Nullable ItemStack item);
    }

    /// One registration with [PacketHooks]. Closing twice does nothing.
    @FunctionalInterface
    interface Hook extends AutoCloseable {

        @Override
        void close();
    }
}
