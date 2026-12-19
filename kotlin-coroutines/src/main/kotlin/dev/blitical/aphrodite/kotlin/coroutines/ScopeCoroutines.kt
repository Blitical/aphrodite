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
 * - **Launched inside an effect?** It is cancelled when that effect runs again, like anything else made there.
 * - A failure is reported like a failing effect's, without breaking the screen.
 * - [CoroutineStart.LAZY] waits for [Job.start]. Any other `start` begins right away.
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
    // Its own scope, so a finished coroutine leaves nothing behind, and cancellation is in place before it runs.
    val lifetime = child()
    val job = CoroutineScope(domain.dispatcher + reporter).launch(start = CoroutineStart.LAZY, block = block)
    lifetime.onCleanup { job.cancel() }
    job.invokeOnCompletion { lifetime.close() }
    if (start != CoroutineStart.LAZY) {
        job.start()
    }
    return job
}

/**
 * Waits `delay` game ticks **without blocking the thread**, and is cancelled if this scope closes first.
 *
 * Call it from a coroutine on this scope's thread, like one from [launch].
 */
public suspend fun Scope.delay(delay: Ticks) {
    if (delay.count == 0L) {
        return
    }
    suspendCancellableCoroutine { continuation ->
        val wait = child()
        var elapsed = false
        wait.onCleanup {
            if (!elapsed) {
                continuation.cancel()
            }
        }
        wait.timeout(delay.count) {
            elapsed = true
            wait.close()
            continuation.resume(Unit)
        }
        continuation.invokeOnCancellation { wait.close() }
    }
}
