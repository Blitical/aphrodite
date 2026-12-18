package dev.blitical.aphrodite.kotlin.coroutines

import dev.blitical.aphrodite.reactive.Resource
import dev.blitical.aphrodite.reactive.Scope
import dev.blitical.aphrodite.reactive.Signal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.future.future
import kotlin.coroutines.CoroutineContext

/**
 * A value **loaded by a suspend function**, as a signal that is [Resource.Loading], then [Resource.Ready] or
 * [Resource.Failed].
 *
 * - `load` runs in `context`, off the scope's thread unless told otherwise.
 * - It is cancelled when the scope closes.
 * - Named apart from [Scope.resource], which takes a `CompletableFuture` and would win the call otherwise.
 *
 * ```kotlin
 * val profile = ui.suspendResource { api.fetchProfile(viewer.uniqueId) }
 * ```
 */
public fun <T : Any> Scope.suspendResource(
    context: CoroutineContext = Dispatchers.Default,
    load: suspend CoroutineScope.() -> T,
): Signal<Resource<T>> = resource {
    val loading = CoroutineScope(context).future(block = load)
    onCleanup { loading.cancel(false) }
    loading
}
