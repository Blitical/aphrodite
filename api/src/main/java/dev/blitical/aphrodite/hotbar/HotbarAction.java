package dev.blitical.aphrodite.hotbar;

/// **How** a player used a hotbar slot, told by [HotbarUse#action()].
public enum HotbarAction {
    /// Right-clicked, at the air, a block or an entity.
    RIGHT_CLICK,
    /// Left-clicked, at the air, a block or an entity.
    LEFT_CLICK,
    /// Pressed the drop key.
    DROP,
    /// Pressed the swap-hands key.
    SWAP_HANDS
}
