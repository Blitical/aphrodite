package dev.blitical.aphrodite.kotlin.coroutines

import dev.blitical.aphrodite.element.RenderContext
import dev.blitical.aphrodite.event.EventHandler
import dev.blitical.aphrodite.event.Propagation
import dev.blitical.aphrodite.event.lifecycle.ScreenResumeEvent
import dev.blitical.aphrodite.inventory.InventoryCanvas
import dev.blitical.aphrodite.inventory.InventoryClick
import dev.blitical.aphrodite.inventory.InventoryScreen
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Waits for the **next event of type `E`** that `accepts` lets through, and consumes it. Other events travel on.
 *
 * - Call it from a coroutine on the screen's thread, like one from [launch].
 * - The listener goes away once it has its event, or the coroutine is cancelled.
 *
 * ```kotlin
 * ui.launch {
 *     val click = ui.awaitEvent<InventoryClick> { it.area() == ClickArea.TOP }
 * }
 * ```
 */
public suspend inline fun <reified E : Any> RenderContext.awaitEvent(
    crossinline accepts: (E) -> Boolean = { true },
): E = awaitEvent(E::class.java) { event -> accepts(event) }

@PublishedApi
internal suspend fun <E : Any> RenderContext.awaitEvent(type: Class<E>, accepts: (E) -> Boolean): E =
    suspendCancellableCoroutine { continuation ->
        val branch = branch()
        branch.on(type, EventHandler { event ->
            if (!continuation.isActive || !accepts(event)) {
                return@EventHandler Propagation.PASS
            }
            branch.close()
            // Resumed after the event finished travelling, so the coroutine never runs inside a handler.
            domain().execute { continuation.resume(event) }
            Propagation.CONSUME
        })
        continuation.invokeOnCancellation { domain().execute(branch::close) }
    }

/** Waits for the next click aimed at this render that `accepts` lets through. */
public suspend inline fun RenderContext.awaitClick(
    crossinline accepts: (InventoryClick) -> Boolean = { true },
): InventoryClick = awaitEvent<InventoryClick>(accepts)

/**
 * Pushes `screen` on top of this one, and waits until it **finishes with a result of type `R`**.
 *
 * - If another plugin refuses the pushed screen, this screen shows again, and the wait ends with null.
 * - If this screen can't navigate right now, like while another push is under way, the wait lasts until the
 *   coroutine is cancelled. Push from a coroutine started by a click to avoid that.
 *
 * @return the result, or null if the pushed screen went back without one
 */
public suspend inline fun <reified R : Any> InventoryCanvas.awaitResult(screen: InventoryScreen): R? =
    awaitResult(screen, R::class.java)

@PublishedApi
internal suspend fun <R : Any> InventoryCanvas.awaitResult(screen: InventoryScreen, type: Class<R>): R? =
    suspendCancellableCoroutine { continuation ->
        val branch = branch()
        fun settle(result: R?) {
            if (continuation.isActive) {
                branch.close()
                domain().execute { continuation.resume(result) }
            }
        }
        // The result arrives before this screen resumes, so resuming without one means there was none.
        branch.on(ScreenResumeEvent::class.java, EventHandler { _ ->
            settle(null)
            Propagation.PASS
        })
        try {
            push(screen, type) { result -> settle(result) }
        } catch (failure: RuntimeException) {
            branch.close()
            throw failure
        }
        continuation.invokeOnCancellation { domain().execute(branch::close) }
    }
