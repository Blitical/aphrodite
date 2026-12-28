package dev.blitical.aphrodite.kotlin

import dev.blitical.aphrodite.reactive.Scope
import dev.blitical.aphrodite.reactive.Signal
import dev.blitical.aphrodite.reactive.time.RelativeTimeFormat
import dev.blitical.aphrodite.reactive.time.Scheduled
import java.time.Clock
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.toJavaDuration

/** Creates a [Scheduled] result using a Kotlin [Duration]. */
public fun <T : Any> scheduledOf(value: T, nextUpdateIn: Duration): Scheduled<T> =
    Scheduled.of(value, nextUpdateIn.toJavaDuration())

/** Creates a [Scheduled] result using [Ticks] (at 50 ms per tick). */
public fun <T : Any> scheduledOf(value: T, nextUpdateIn: Ticks): Scheduled<T> =
    Scheduled.of(value, java.time.Duration.ofMillis(Math.multiplyExact(nextUpdateIn.count, 50L)))

/**
 * A reactive relative-time signal for [target], configured via [format] (defaults to [RelativeTimeFormat.longEnglish]).
 */
public fun Scope.relativeTime(
    target: Instant,
    format: RelativeTimeFormat = RelativeTimeFormat.longEnglish(),
    clock: Clock? = null,
    configure: RelativeTimeFormat.() -> RelativeTimeFormat,
): Signal<String> {
    val configured = format.configure()
    return if (clock != null) relativeTime(target, configured, clock) else relativeTime(target, configured)
}

/**
 * A reactive relative-time signal for a reactive [target], configured via [format] (defaults to
 * [RelativeTimeFormat.longEnglish]).
 */
public fun Scope.relativeTime(
    target: Signal<Instant>,
    format: RelativeTimeFormat = RelativeTimeFormat.longEnglish(),
    clock: Clock? = null,
    configure: RelativeTimeFormat.() -> RelativeTimeFormat,
): Signal<String> {
    val configured = format.configure()
    return if (clock != null) relativeTime(target, configured, clock) else relativeTime(target, configured)
}
