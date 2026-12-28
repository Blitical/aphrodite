package dev.blitical.aphrodite.kotlin

import dev.blitical.aphrodite.reactive.Scope
import dev.blitical.aphrodite.reactive.Signal
import dev.blitical.aphrodite.reactive.time.Timer

/**
 * A number of **game ticks**, 20 per second. Costs nothing at runtime: it is a plain `long`.
 *
 * ```kotlin
 * scope.every(1.seconds) { clock.modify { it + 1 } }
 * ```
 */
@JvmInline
public value class Ticks(public val count: Long) : Comparable<Ticks> {

    init {
        require(count >= 0) { "Ticks can't be negative, got $count" }
    }

    /** @throws ArithmeticException if the sum overflows a `long` */
    public operator fun plus(other: Ticks): Ticks = Ticks(Math.addExact(count, other.count))

    /** @throws ArithmeticException if the product overflows a `long` */
    public operator fun times(factor: Int): Ticks = Ticks(Math.multiplyExact(count, factor.toLong()))

    override fun compareTo(other: Ticks): Int = count.compareTo(other.count)

    public companion object {
        public const val PER_SECOND: Long = 20
    }
}

public val Int.ticks: Ticks
    get() = Ticks(toLong())

public val Int.seconds: Ticks
    get() = Ticks(toLong() * Ticks.PER_SECOND)

public val Int.minutes: Ticks
    get() = Ticks(toLong() * Ticks.PER_SECOND * 60)

/** Runs `task` once after `delay`, unless this scope closes first. */
public fun Scope.after(delay: Ticks, task: () -> Unit): Timer = timeout(delay.count, task)

/** Runs `task` every `period` until this scope closes, or the returned timer is closed. */
public fun Scope.every(period: Ticks, task: () -> Unit): Timer = interval(period.count, task)

/** Polls `sampler` every `period`, updating only when its `toString()` changes. */
public fun <T : Any> Scope.poll(period: Ticks, sampler: () -> T): Signal<T> =
    poll(period.count, sampler)

/** Like [poll], with a custom equality check. */
public fun <T : Any> Scope.poll(
    period: Ticks,
    equality: (T, T) -> Boolean,
    sampler: () -> T,
): Signal<T> = poll(period.count, sampler, equality)
