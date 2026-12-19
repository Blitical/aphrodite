package dev.blitical.aphrodite.core.packet;

import dev.blitical.aphrodite.hotbar.HotbarAction;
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

    /// Starts packet work for **the next window `viewer` opens**. Call it right before opening that window.
    ///
    /// Everything done through the result only ever touches that window, even while the client still shows the old
    /// one, or already shows a newer one. Close it once the window is gone or replaced. Viewer's thread only.
    @NotNull Window expectWindow(@NotNull Player viewer);

    /// Whether `viewer`'s click on `rawSlot` of window `containerId` was made **before their client got the window's
    /// latest slots**. Call it once for every click Paper reports, in order. `false` when it can't be told.
    boolean clickedStale(@NotNull Player viewer, int containerId, int rawSlot);

    /// Sends `viewer` their real lower inventory and hotbar again, after something drew over them. Viewer's thread
    /// only.
    void restoreInventory(@NotNull Player viewer);

    /// Sends `viewer` a picture for the map with id `mapId`. Items showing that map show it when held or framed.
    ///
    /// @param colors 128 × 128 map colour ids, row by row. **Sent as they are**, so don't change them afterwards.
    void showMap(@NotNull Player viewer, int mapId, byte @NotNull [] colors);

    /// Starts drawing over `viewer`'s hotbar, showing nothing until [Hotbar#show(int, ItemStack)]. Replaces a hotbar
    /// drawn before. Viewer's thread only.
    ///
    /// @param uses hears each use of the held slot, **on a network thread**
    @NotNull Hotbar drawHotbar(@NotNull Player viewer, @NotNull HotbarUses uses);

    /// Packet work for **one window**, from [#expectWindow(Player)]. Viewer's thread only, unless noted.
    ///
    /// Methods called before the window opened take effect as it opens.
    interface Window extends Hook {

        /// The lower inventory's cells: three rows, then the hotbar.
        int OVERLAY_CELLS = 36;

        /// The window's id once it opened, or -1 before. **Any thread.**
        int containerId();

        /// Shows `title` on the window. An open window gets it **without reopening**: send its items again right
        /// after, since the client empties a window it opens.
        ///
        /// @param title the title as the viewer should read it, already translated
        void title(@NotNull Component title);

        /// While `holding` says so, **closing the window on the client is undone right there**: the server never
        /// hears of it, and the client gets the window back. `held` then runs **on a network thread**, to send the
        /// items again. `holding` also runs on a network thread.
        void holdClose(@NotNull BooleanSupplier holding, @NotNull Runnable held);

        /// Draws over the window's lower inventory, showing nothing until [#showOverlay(int, ItemStack)].
        ///
        /// @param rawSlots the raw slot showing each cell, counting the three main rows first, then the hotbar
        void overlay(int @NotNull [] rawSlots);

        /// Shows `item` in overlay cell `cell`. Null shows nothing.
        void showOverlay(int cell, @Nullable ItemStack item);

        /// Shows the ghost of a shaped recipe in the window's crafting grid, like the recipe book does. It comes back
        /// whenever the window is shown again through packets.
        ///
        /// @param ingredients `width` × `height` items, row by row. Null leaves a cell empty.
        void ghostRecipe(int width, int height, @NotNull List<@Nullable ItemStack> ingredients,
                @NotNull ItemStack result);
    }

    /// A hotbar drawn over the player's real one, from [#drawHotbar(Player, HotbarUses)]. **Any thread.**
    ///
    /// Closing it stops drawing. Send the real items again with [#restoreInventory(Player)].
    interface Hotbar extends Hook {

        int SLOTS = 9;

        /// Shows `item` in `slot`. Null shows nothing.
        void show(int slot, @Nullable ItemStack item);

        /// Stops drawing for now, like while a window shows the real items anyway.
        void pause();

        /// Draws again, sending every slot.
        void resume();
    }

    /// Hears the uses of a drawn hotbar's held slot. Only told while it draws.
    @FunctionalInterface
    interface HotbarUses {

        void used(int slot, @NotNull HotbarAction action);
    }

    /// One registration with [PacketHooks]. Closing twice does nothing.
    @FunctionalInterface
    interface Hook extends AutoCloseable {

        @Override
        void close();
    }
}
