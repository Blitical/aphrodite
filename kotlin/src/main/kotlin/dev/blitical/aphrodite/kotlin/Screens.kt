package dev.blitical.aphrodite.kotlin

import dev.blitical.aphrodite.hotbar.HotbarCanvas
import dev.blitical.aphrodite.hotbar.HotbarScreen
import dev.blitical.aphrodite.inventory.InventoryCanvas
import dev.blitical.aphrodite.inventory.InventoryScreen
import dev.blitical.aphrodite.inventory.menu.MenuControls
import dev.blitical.aphrodite.inventory.menu.MenuKind
import net.kyori.adventure.text.Component

/**
 * How a screen behaves, set inside [screen] and [chest].
 *
 * - **closable**: whether the player can close it themselves. `true` unless set.
 * - **freezeWhilePaused**: whether its effects stop while a pushed screen covers it. `false` unless set, so paused
 *   screens keep updating.
 * - **strictLock**: whether a locked screen also undoes closes by other plugins.
 */
@AphroditeDsl
public class ScreenOptionsScope @PublishedApi internal constructor() {

    public var closable: Boolean = true
    public var freezeWhilePaused: Boolean = false
    public var strictLock: Boolean = false

    @PublishedApi
    internal fun applyTo(builder: InventoryScreen.Builder): InventoryScreen.Builder {
        builder.closable(closable)
        if (freezeWhilePaused) {
            builder.freezeWhilePaused()
        }
        if (strictLock) {
            builder.strictLock()
        }
        return builder
    }
}

/**
 * A screen of `kind` titled `title`. `setup` runs **once per viewer**, with the screen's canvas as `this`.
 *
 * ```kotlin
 * val menu = screen(MenuKind.HOPPER, text("Pick one"), { closable = false }) {
 *     this[2] = item(Material.EMERALD) { name(text("Confirm")) }.onClick { close() }
 * }
 * ```
 */
public inline fun screen(
    kind: MenuKind<*>,
    title: Component,
    options: ScreenOptionsScope.() -> Unit = {},
    noinline setup: @AphroditeDsl InventoryCanvas.() -> Unit,
): InventoryScreen {
    val builder = InventoryScreen.builder(kind).title(title).setup(setup)
    return ScreenOptionsScope().apply(options).applyTo(builder).build()
}

/**
 * A screen whose menu has controls, like a furnace's progress, given to `setup` as `controls`.
 *
 * ```kotlin
 * menuScreen(MenuKind.FURNACE, text("Smelter")) { furnace -> furnace.cookProgress(progress) }
 * ```
 */
public inline fun <M : MenuControls> menuScreen(
    kind: MenuKind<M>,
    title: Component,
    options: ScreenOptionsScope.() -> Unit = {},
    noinline setup: @AphroditeDsl InventoryCanvas.(controls: M) -> Unit,
): InventoryScreen {
    val builder = InventoryScreen.builder(kind).title(title).setup(kind) { canvas, controls -> canvas.setup(controls) }
    return ScreenOptionsScope().apply(options).applyTo(builder).build()
}

/** A chest screen of `rows` rows, 1 to 6. */
public inline fun chest(
    rows: Int,
    title: Component,
    options: ScreenOptionsScope.() -> Unit = {},
    noinline setup: @AphroditeDsl InventoryCanvas.() -> Unit,
): InventoryScreen = screen(MenuKind.chest(rows), title, options, setup)

/**
 * A screen drawn on the player's hotbar. Needs PacketEvents.
 *
 * ```kotlin
 * val lobby = hotbar {
 *     this[0] = item(Material.COMPASS) { name(text("Servers")) }.onUse { servers.open(it.viewer()) }
 * }
 * ```
 */
public fun hotbar(setup: @AphroditeDsl HotbarCanvas.() -> Unit): HotbarScreen = HotbarScreen.of(setup)
