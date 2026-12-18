package dev.blitical.aphrodite.inventory;

import dev.blitical.aphrodite.event.TargetedEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.jetbrains.annotations.NotNull;

/// A click in a screen's view, routed to **the element shown in the clicked slot**.
///
/// Two separate choices are made about every click:
///
/// - **Does it keep travelling?** That's the [dev.blitical.aphrodite.event.Propagation] your handler returns.
/// - **Does vanilla still move items?** Only if a handler or fallback calls [#allowVanilla()]. **By default it
///   doesn't**, so items can't be taken out of or put into a screen by accident.
///
/// Some clicks are always cancelled in this version, even with `allowVanilla()`, because they would move items into
/// or out of the screen from elsewhere: shift-clicking from the player's inventory and double-click collecting.
public interface InventoryClick extends TargetedEvent {

    /// The raw slot of the view, like [org.bukkit.event.inventory.InventoryClickEvent#getRawSlot()].
    int rawSlot();

    @NotNull ClickArea area();

    @NotNull ClickType type();

    @NotNull InventoryAction action();

    /// The number key pressed, from 0 to 8, or -1 if this isn't a number key click.
    int hotbarButton();

    /// The id stamped on the item on the cursor, or [ItemIds#NONE] if it has none.
    long cursorItemId();

    /// Whether the click involves an item **whose id this screen has retired**, like an outdated copy of a button
    /// still on the cursor.
    ///
    /// - It is `true` when the clicked item or the cursor item carries an id that was replaced, or that this screen
    ///   never issued.
    /// - **It can't detect "clicked just as the slot changed".** The server reads the clicked item from its own
    ///   inventory, which already holds the new item, so that click looks current.
    /// - **Ids follow what a slot looks like, not which element drew it.** A button replaced by an identical-looking
    ///   one keeps its id, so the click goes to whichever element shows there now.
    /// - For buttons where acting on an outdated view is harmful, like buy or confirm buttons, add
    ///   [Item#debounce(long)], and still check on the server that the action is allowed.
    ///
    /// Telling exactly what the client saw would need a future protocol bridge that compares the container's
    /// `stateId`. Aphrodite doesn't do that yet.
    boolean stale();

    /// Whether **Paper or another plugin refused this click** before Aphrodite saw it, like for a spectator or in a
    /// protected area. Elements that move real items, like [dev.blitical.aphrodite.inventory.storage.InputSlot],
    /// do nothing then.
    boolean denied();

    /// Lets vanilla Minecraft **handle this click as usual**, so items can move in the player's own inventory.
    ///
    /// - **It only works for clicks that stay inside the player's inventory.** Clicks on the screen's slots, and
    ///   clicks that would move items into or out of the screen, like shift-clicking or double-clicking, stay
    ///   cancelled. The screen owns what it shows.
    /// - A click another plugin already cancelled stays cancelled.
    ///
    /// This doesn't stop the click from travelling. Return [dev.blitical.aphrodite.event.Propagation#CONSUME] for that.
    void allowVanilla();

    boolean isVanillaAllowed();
}
