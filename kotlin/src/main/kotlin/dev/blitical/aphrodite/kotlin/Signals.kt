package dev.blitical.aphrodite.kotlin

import dev.blitical.aphrodite.reactive.MutableSignal
import dev.blitical.aphrodite.reactive.Scope
import dev.blitical.aphrodite.reactive.Signal
import java.util.Optional
import kotlin.properties.ReadOnlyProperty
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Reads a signal **as a property**, tracked like [Signal.get].
 *
 * ```kotlin
 * val count by scope.signal(0)
 * ```
 */
public operator fun <T : Any> Signal<T>.getValue(thisRef: Any?, property: KProperty<*>): T = get()

/** Writes a signal **as a property**, like [MutableSignal.set]. */
public operator fun <T : Any> MutableSignal<T>.setValue(thisRef: Any?, property: KProperty<*>, value: T) {
    set(value)
}

/**
 * A signal that may hold **nothing**, stored as an [Optional] because signal values are never null.
 *
 * ```kotlin
 * val selected = scope.nullableSignal<Player>()
 * var target by selected.nullable()
 * target = null
 * ```
 */
public fun <T : Any> Scope.nullableSignal(initial: T? = null): MutableSignal<Optional<T>> =
    signal(Optional.ofNullable(initial))

/** What the signal holds, or null if nothing. Tracked. */
public val <T : Any> Signal<Optional<T>>.orNull: T?
    get() = get().orElse(null)

/** Reads an optional signal as a nullable property. */
public fun <T : Any> Signal<Optional<T>>.nullable(): ReadOnlyProperty<Any?, T?> =
    ReadOnlyProperty { _, _ -> orNull }

/** Reads and writes an optional signal as a nullable property. */
public fun <T : Any> MutableSignal<Optional<T>>.nullable(): ReadWriteProperty<Any?, T?> =
    object : ReadWriteProperty<Any?, T?> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): T? = orNull

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T?) {
            set(Optional.ofNullable(value))
        }
    }

/** A signal computed from this one, owned by `scope`. */
public inline fun <T : Any, R : Any> Signal<T>.map(scope: Scope, crossinline transform: (T) -> R): Signal<R> =
    scope.computed { transform(get()) }

/** Changes the value based on the current one, on the owning thread. Shorthand for [MutableSignal.update]. */
public inline fun <T : Any> MutableSignal<T>.modify(crossinline change: (T) -> T) {
    update { current -> change(current) }
}
