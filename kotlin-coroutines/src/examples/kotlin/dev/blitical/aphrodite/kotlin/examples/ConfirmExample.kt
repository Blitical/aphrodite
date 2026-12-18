package dev.blitical.aphrodite.kotlin.examples

import dev.blitical.aphrodite.inventory.InventoryScreen
import dev.blitical.aphrodite.inventory.menu.MenuKind
import dev.blitical.aphrodite.kotlin.chest
import dev.blitical.aphrodite.kotlin.coroutines.awaitResult
import dev.blitical.aphrodite.kotlin.coroutines.launch
import dev.blitical.aphrodite.kotlin.item
import dev.blitical.aphrodite.kotlin.onClick
import dev.blitical.aphrodite.kotlin.screen
import dev.blitical.aphrodite.kotlin.set
import net.kyori.adventure.text.Component.text
import org.bukkit.Material

/** Asks yes or no on a locked screen, and finishes with the answer. */
internal val confirm: InventoryScreen = screen(MenuKind.HOPPER, text("Are you sure?"), { closable = false }) {
    this[1] = item(Material.LIME_WOOL) { name(text("Yes")) }.onClick { finish(true) }
    this[3] = item(Material.RED_WOOL) { name(text("No")) }.onClick { finish(false) }
}

/** Deletes something only after the player confirmed, written as straight-line code. */
internal val deleteHome: InventoryScreen = chest(1, text("Home")) {
    this[4] = item(Material.TNT) { name(text("Delete home")) }.onClick {
        launch {
            val confirmed = awaitResult<Boolean>(confirm) ?: false
            viewer().sendMessage(text(if (confirmed) "Home deleted" else "Kept your home"))
        }
    }
}
