package dev.blitical.aphrodite.kotlin.examples

import dev.blitical.aphrodite.inventory.ClickArea
import dev.blitical.aphrodite.inventory.InventoryScreen
import dev.blitical.aphrodite.kotlin.chest
import dev.blitical.aphrodite.kotlin.coroutines.awaitClick
import dev.blitical.aphrodite.kotlin.coroutines.delay
import dev.blitical.aphrodite.kotlin.coroutines.launch
import dev.blitical.aphrodite.kotlin.coroutines.suspendResource
import dev.blitical.aphrodite.kotlin.item
import dev.blitical.aphrodite.kotlin.itemStack
import dev.blitical.aphrodite.kotlin.nullable
import dev.blitical.aphrodite.kotlin.nullableSignal
import dev.blitical.aphrodite.kotlin.seconds
import dev.blitical.aphrodite.kotlin.set
import dev.blitical.aphrodite.reactive.Resource
import java.util.UUID
import net.kyori.adventure.text.Component.text
import org.bukkit.Material

private suspend fun fetchRank(player: UUID): String {
    kotlinx.coroutines.delay(500)
    return if (player.leastSignificantBits % 2 == 0L) "Knight" else "Squire"
}

/** Loads a rank with a suspend function, then waits for clicks one after another. */
internal val profile: InventoryScreen = chest(3, text("Profile")) {
    val rank = suspendResource { fetchRank(viewer().uniqueId) }
    val picked = nullableSignal<Int>()
    var lastPicked by picked.nullable()

    this[13] = item(computed {
        when (val loaded = rank.get()) {
            is Resource.Loading -> itemStack(Material.GRAY_DYE) { name(text("Loading...")) }
            is Resource.Ready -> itemStack(Material.GOLDEN_HELMET) { name(text(loaded.value())) }
            is Resource.Failed -> itemStack(Material.BARRIER) { name(text("Couldn't load")) }
        }
    })

    launch {
        repeat(3) {
            val click = awaitClick { it.area() == ClickArea.TOP }
            lastPicked = click.rawSlot()
            delay(1.seconds)
        }
        viewer().sendMessage(text("You picked three times, last ${lastPicked ?: "nothing"}"))
    }
}
