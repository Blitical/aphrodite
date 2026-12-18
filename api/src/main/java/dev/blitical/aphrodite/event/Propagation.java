package dev.blitical.aphrodite.event;

/// What an [EventHandler] wants to happen to the event next.
///
/// This only decides whether **other handlers** still see the event. Whether vanilla Minecraft still acts on a click
/// is a separate choice, see [dev.blitical.aphrodite.inventory.InventoryClick#allowVanilla()].
public enum Propagation {
    /// The event stops here. No later handler and no fallback sees it.
    CONSUME,
    /// The event keeps travelling to the next handler.
    PASS
}
