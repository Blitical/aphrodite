package dev.blitical.aphrodite.inventory;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

/// One slot of an open inventory screen, **as the viewer's window holds it right now**.
///
/// The game sometimes changes an item on its own, like a bundle remembering which entry the player scrolled to.
/// A live slot lets you see that change and undo it, without writing into the window behind Aphrodite's back.
///
/// Viewer's thread only.
public interface LiveSlot {

    /// The slot in the screen, counting from 0.
    int index();

    /// A copy of the item the window holds in this slot, or null if it is empty.
    @Nullable ItemStack item();

    /// Puts the item the screen rendered back into the slot, and **sends it to the player again**, replacing whatever
    /// the game or the client changed about it.
    void refresh();
}
