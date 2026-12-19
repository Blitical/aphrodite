package dev.blitical.aphrodite.kotlin.coroutines

import dev.blitical.aphrodite.Screen
import dev.blitical.aphrodite.element.RenderContext
import dev.blitical.aphrodite.event.EventHandler
import dev.blitical.aphrodite.event.Propagation
import dev.blitical.aphrodite.event.lifecycle.ScreenResumeEvent
import dev.blitical.aphrodite.flow.ScreenNavigator
import dev.blitical.aphrodite.inventory.InventoryClick
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Waits for the **next event of type `E`** that `accepts` lets through, and consumes it. Other events travel on.
 *
 * - Call it from a coroutine on the screen's thread, like one from [launch].
 * - The listener goes away once it has its event, or the coroutine is cancelled.
 * - **This render closes first?** The coroutine is cancelled.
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
        val wait = Wait(branch(), continuation)
        wait.branch.on(type, EventHandler { event ->
            if (wait.isSettled || !accepts(event)) {
                return@EventHandler Propagation.PASS
            }
            wait.settle(event)
            Propagation.CONSUME
        })
    }

/** Waits for the next click aimed at this render that `accepts` lets through. */
public suspend inline fun RenderContext.awaitClick(
    crossinline accepts: (InventoryClick) -> Boolean = { true },
): InventoryClick = awaitEvent<InventoryClick>(accepts)

/**
 * Pushes `screen` on top of the screen this render belongs to, and waits until it **finishes with a result of type
 * `R`**.
 *
 * - **Ends with null** if the pushed screen goes back without a result, if this screen was busy navigating, or if
 *   another plugin refused the pushed screen.
 * - **Cancelled before the push got its turn?** Nothing opens. Once the pushed screen is open, cancelling leaves it
 *   open, and its result is dropped.
 * - **This screen closes first**, like when the player closes the whole stack? The coroutine is cancelled.
 * - Only works in screens that stack, like inventory screens and dialogs: elsewhere, like in a hotbar, it throws
 *   [NoSuchElementException]. Screens that can't be stacked, like hotbars, can't be pushed either, and throw
 *   [IllegalArgumentException].
 *
 * @return the result, or null if there was none
 */
public suspend inline fun <reified R : Any> RenderContext.awaitResult(screen: Screen): R? =
    awaitResult(screen, R::class.java)

@PublishedApi
internal suspend fun <R : Any> RenderContext.awaitResult(screen: Screen, type: Class<R>): R? =
    suspendCancellableCoroutine { continuation ->
        val wait = Wait<R?>(branch(), continuation)
        // The result arrives before this screen resumes, so resuming without one means there was none.
        wait.branch.on(ScreenResumeEvent::class.java, EventHandler { _ ->
            wait.settle(null)
            Propagation.PASS
        })
        try {
            ScreenNavigator.of(this).push(screen, type, wait.branch, { result -> wait.settle(result) },
                { wait.settle(null) })
        } catch (failure: RuntimeException) {
            wait.abandon()
            throw failure
        }
    }
