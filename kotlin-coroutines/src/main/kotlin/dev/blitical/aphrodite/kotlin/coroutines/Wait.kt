package dev.blitical.aphrodite.kotlin.coroutines

import dev.blitical.aphrodite.element.RenderContext
import kotlinx.coroutines.CancellableContinuation
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * One suspended wait, listening through its own `branch`, that **ends exactly once**:
 *
 * - [settle] resumes the coroutine with a value.
 * - Cancelling the coroutine closes the branch.
 * - Closing the branch, like when the screen closes, cancels the coroutine.
 */
internal class Wait<T>(
    val branch: RenderContext,
    private val continuation: CancellableContinuation<T>,
) {

    private val settled = AtomicBoolean()

    init {
        branch.onCleanup {
            if (settled.compareAndSet(false, true)) {
                continuation.cancel()
            }
        }
        continuation.invokeOnCancellation { abandon() }
    }

    val isSettled: Boolean
        get() = settled.get()

    /** Resumes with `result` after the current event finished travelling, so the coroutine never runs in a handler. */
    fun settle(result: T) {
        if (!settled.compareAndSet(false, true)) {
            return
        }
        branch.close()
        branch.domain().execute({ continuation.resume(result) }, { continuation.cancel() })
    }

    /** Ends the wait without resuming. Safe from any thread. */
    fun abandon() {
        settled.set(true)
        branch.close()
    }
}
