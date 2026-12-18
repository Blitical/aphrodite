package dev.blitical.aphrodite.kotlin

/**
 * Marks Aphrodite's Kotlin builders, so an inner block **can't reach an outer builder by accident**.
 *
 * Inside `item { }` within `screen { }`, `name(...)` always means the item's name.
 */
@DslMarker
@Target(AnnotationTarget.CLASS, AnnotationTarget.TYPE)
public annotation class AphroditeDsl
