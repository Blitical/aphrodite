package dev.blitical.aphrodite.kotlin

import dev.blitical.aphrodite.element.Element
import dev.blitical.aphrodite.hotbar.HotbarUse
import dev.blitical.aphrodite.inventory.InventoryClick
import dev.blitical.aphrodite.inventory.Item
import dev.blitical.aphrodite.inventory.ItemCell
import dev.blitical.aphrodite.item.ItemBuilder
import dev.blitical.aphrodite.reactive.Signal
import net.kyori.adventure.text.ComponentLike
import org.bukkit.Material
import org.bukkit.inventory.ItemStack

/**
 * Builds an item stack. Everything [ItemBuilder] offers is reachable through [edit].
 *
 * ```kotlin
 * val sword = itemStack(Material.DIAMOND_SWORD) {
 *     name(text("Blade"))
 *     lore(text("Sharp"), text("Shiny"))
 *     glint = true
 * }
 * ```
 */
@AphroditeDsl
public class ItemScope @PublishedApi internal constructor(@PublishedApi internal val builder: ItemBuilder) {

    public var amount: Int = 1
        set(count) {
            field = count
            builder.amount(count)
        }

    public var glint: Boolean = false
        set(shown) {
            field = shown
            builder.glint(shown)
        }

    public fun name(name: ComponentLike) {
        builder.name(name)
    }

    public fun lore(vararg lines: ComponentLike) {
        builder.lore(*lines)
    }

    public fun hideTooltip() {
        builder.hideTooltip()
    }

    /** Anything else [ItemBuilder] can do. */
    public fun edit(change: ItemBuilder.() -> Unit) {
        builder.change()
    }
}

public inline fun itemStack(material: Material, build: ItemScope.() -> Unit = {}): ItemStack =
    ItemScope(ItemBuilder.of(material)).apply(build).builder.build()

/** An element showing a new item of `material`. */
public inline fun item(material: Material, build: ItemScope.() -> Unit = {}): Element<ItemCell> =
    Item.of(itemStack(material, build))

/** An element showing `stack`. */
public fun item(stack: ItemStack): Element<ItemCell> = Item.of(stack)

/** An element showing whatever `stack` holds, following it. */
public fun item(stack: Signal<ItemStack>): Element<ItemCell> = Item.of(stack)

/** This element, running `action` when clicked. The click stops here. */
public fun Element<ItemCell>.onClick(action: (InventoryClick) -> Unit): Element<ItemCell> =
    with(Item.onClick(action))

/** This element, running `action` for the clicks `accepts` lets through. Other clicks travel on. */
public fun Element<ItemCell>.onClick(
    accepts: (InventoryClick) -> Boolean,
    action: (InventoryClick) -> Unit,
): Element<ItemCell> = with(Item.onClick(accepts, action))

/** This element, running `action` when the player uses its hotbar slot. The use stops here. */
public fun Element<ItemCell>.onUse(action: (HotbarUse) -> Unit): Element<ItemCell> = with(Item.onUse(action))
