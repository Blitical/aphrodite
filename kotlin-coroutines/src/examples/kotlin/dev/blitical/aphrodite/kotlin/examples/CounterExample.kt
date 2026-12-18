package dev.blitical.aphrodite.kotlin.examples

import dev.blitical.aphrodite.inventory.InventoryScreen
import dev.blitical.aphrodite.kotlin.chest
import dev.blitical.aphrodite.kotlin.every
import dev.blitical.aphrodite.kotlin.getValue
import dev.blitical.aphrodite.kotlin.item
import dev.blitical.aphrodite.kotlin.modify
import dev.blitical.aphrodite.kotlin.onClick
import dev.blitical.aphrodite.kotlin.seconds
import dev.blitical.aphrodite.kotlin.set
import net.kyori.adventure.text.Component.text
import org.bukkit.Material

/** A counter that ticks every second and resets on click, with signals read as properties. */
internal val counter: InventoryScreen = chest(3, text("Counter")) {
    val clicks = signal(0)
    val count by clicks
    every(1.seconds) { clicks.modify { it + 1 } }

    title(computed { text("Counted $count") })
    this[13] = item(Material.CLOCK) { name(text("Reset")) }.onClick { clicks.set(0) }
}
