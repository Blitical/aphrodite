package dev.blitical.aphrodite.kotlin

import dev.blitical.aphrodite.element.Element
import dev.blitical.aphrodite.hotbar.HotbarCanvas
import dev.blitical.aphrodite.inventory.InventoryCanvas
import dev.blitical.aphrodite.inventory.ItemCell
import dev.blitical.aphrodite.layout.Canvas
import dev.blitical.aphrodite.layout.LayerHandle

/**
 * Puts `element` in slot `index`, counted row by row from the top-left, at z 0.
 *
 * ```kotlin
 * this[13] = item(Material.DIAMOND)
 * ```
 */
public operator fun InventoryCanvas.set(index: Int, element: Element<ItemCell>) {
    slot(index, element)
}

/** Puts `element` at column `x`, row `y`, at z 0. */
public operator fun <C : Any> Canvas<C>.set(x: Int, y: Int, element: Element<C>) {
    set(x, y, element, 0)
}

/** Puts `element` in slot `index` at height `z`, so it covers lower layers. */
public fun InventoryCanvas.slot(index: Int, z: Int, element: () -> Element<ItemCell>): LayerHandle =
    slot(index, element(), z)

/** Draws `element` in hotbar slot `slot`, 0 to 8. */
public operator fun HotbarCanvas.set(slot: Int, element: Element<ItemCell>) {
    slot(slot, element)
}
