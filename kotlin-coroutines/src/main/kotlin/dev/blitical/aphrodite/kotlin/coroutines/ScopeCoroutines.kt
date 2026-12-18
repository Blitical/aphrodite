package dev.blitical.aphrodite.kotlin.coroutines

import dev.blitical.aphrodite.kotlin.Ticks
import dev.blitical.aphrodite.reactive.Scope
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Starts a coroutine **on this scope's thread**, cancelled when the scope closes.
 *
 * - A failure is reported like a failing effect's, without breaking the screen.
 * - Owning thread only, like everything else on a scope.
 *
 * ```kotlin
 * ui.launch {
 *     val stats = withContext(Dispatchers.IO) { database.load(viewer) }
 *     shown.set(stats)
 * }
 * ```
 */
public fun Scope.launch(
    start: CoroutineStart = CoroutineStart.DEFAULT,
    block: suspend CoroutineScope.() -> Unit,
): Job {
    val domain = domain()
    val reporter = CoroutineExceptionHandler { _, error -> domain.report(error) }
    val job = CoroutineScope(domain.dispatcher + reporter).launch(start = start, block = block)
    onCleanup { job.cancel() }
    return job
}

/**
 * Waits `delay` game ticks **without blocking the thread**. Call it from a coroutine on a scope's thread, like one
 * from [launch].
 */
public suspend fun Scope.delay(delay: Ticks) {
    if (delay.count == 0L) {
        return
    }
    suspendCancellableCoroutine { continuation ->
        val timer = timeout(delay.count) { continuation.resume(Unit) }
        continuation.invokeOnCancellation { domain().execute(timer::close) }
    }
}
