package dev.blitical.aphrodite.kotlin.coroutines

import dev.blitical.aphrodite.reactive.Domain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlin.coroutines.CoroutineContext

/**
 * Runs coroutines **on a domain's thread**: the main thread on Paper, a region or entity thread on Folia.
 *
 * - Code already on that thread keeps running without a hop.
 * - **A retired domain drops tasks**, like when its entity was removed. A coroutine caught by that is cancelled,
 *   and finishes on [Dispatchers.Default], so its `finally` blocks still run, just off the domain's thread.
 */
public class DomainDispatcher(public val domain: Domain) : CoroutineDispatcher() {

    override fun isDispatchNeeded(context: CoroutineContext): Boolean = !domain.isOwnerThread

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        domain.execute(block) {
            context.cancel(CancellationException("$domain retired before the coroutine could resume"))
            Dispatchers.Default.dispatch(context, block)
        }
    }

    override fun equals(other: Any?): Boolean = other is DomainDispatcher && other.domain == domain

    override fun hashCode(): Int = domain.hashCode()

    override fun toString(): String = "DomainDispatcher($domain)"
}

/** A dispatcher running coroutines on this domain's thread. */
public val Domain.dispatcher: CoroutineDispatcher
    get() = DomainDispatcher(this)
