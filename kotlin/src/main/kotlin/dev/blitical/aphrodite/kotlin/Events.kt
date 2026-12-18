package dev.blitical.aphrodite.kotlin

import dev.blitical.aphrodite.element.Element
import dev.blitical.aphrodite.element.Modifier
import dev.blitical.aphrodite.element.RenderContext
import dev.blitical.aphrodite.event.EventHandler
import dev.blitical.aphrodite.event.Propagation
import dev.blitical.aphrodite.inventory.InventoryCanvas
import dev.blitical.aphrodite.layout.Canvas
import dev.blitical.aphrodite.layout.CellHandler
import dev.blitical.aphrodite.layout.Position

/**
 * Listens to events of type `E` aimed at this render, or sent to the whole screen. The type comes from the lambda.
 *
 * ```kotlin
 * on<ScreenResumeEvent> { refresh(); Propagation.PASS }
 * ```
 */
public inline fun <reified E : Any> RenderContext.on(noinline handler: (E) -> Propagation) {
    on(E::class.java, EventHandler(handler))
}

/** Like [on], for events aimed at a cell of this canvas, which `handler` also gets. */
public inline fun <reified E : Any> Canvas<*>.onCell(noinline handler: (E, Position) -> Propagation) {
    onCell(E::class.java, CellHandler(handler))
}

/** Runs `fallback` for events of type `E` nobody consumed. */
public inline fun <reified E : Any> InventoryCanvas.onUnhandled(noinline fallback: (E) -> Unit) {
    onUnhandled(E::class.java, fallback)
}

/** A modifier listening to events of type `E` aimed at the element it wraps. */
public inline fun <reified E : Any, O : Any> listening(noinline handler: (E) -> Propagation): Modifier<O> =
    Modifier.on(E::class.java, EventHandler(handler))

/** This element, also listening to events of type `E` aimed at it. */
public inline fun <reified E : Any, O : Any> Element<O>.on(noinline handler: (E) -> Propagation): Element<O> =
    with(listening<E, O>(handler))
