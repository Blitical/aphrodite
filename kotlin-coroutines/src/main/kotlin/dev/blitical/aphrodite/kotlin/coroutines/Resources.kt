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
 * - **Signals read inside `load` aren't followed**, since it runs elsewhere. Read them in `input` instead.
 * - Named apart from [Scope.resource], which takes a `CompletableFuture` and would win the call otherwise.
 *
 * ```kotlin
 * val profile = ui.suspendResource { api.fetchProfile(viewer.uniqueId) }
 * ```
 */
public fun <T : Any> Scope.suspendResource(
    context: CoroutineContext = Dispatchers.Default,
    load: suspend CoroutineScope.() -> T,
): Signal<Resource<T>> = suspendResource({ }, context) { load() }

/**
 * Like the other `suspendResource`, but **loads again whenever a signal read in `input` changes**.
 *
 * - `input` runs on the scope's thread, so it can read signals. What it returns is handed to `load`.
 * - A load still running when the input changes is cancelled.
 *
 * ```kotlin
 * val page = ui.suspendResource({ pageNumber.get() }) { number -> api.fetchPage(number) }
 * ```
 */
public fun <I, T : Any> Scope.suspendResource(
    input: () -> I,
    context: CoroutineContext = Dispatchers.Default,
    load: suspend CoroutineScope.(I) -> T,
): Signal<Resource<T>> = resource {
    val wanted = input()
    val loading = CoroutineScope(context).future { load(wanted) }
    onCleanup { loading.cancel(false) }
    loading
}
