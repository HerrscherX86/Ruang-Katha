package id.my.f1zz.ruangkatha.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Injectable coroutine dispatchers.
 *
 * Domain and data code depends on this abstraction instead of [Dispatchers] directly so unit
 * tests can substitute deterministic dispatchers.
 */
interface AppDispatchers {
    val default: CoroutineDispatcher
    val io: CoroutineDispatcher
}

/** Production [AppDispatchers] backed by the standard coroutine dispatchers. */
object DefaultAppDispatchers : AppDispatchers {
    override val default: CoroutineDispatcher = Dispatchers.Default
    override val io: CoroutineDispatcher = Dispatchers.IO
}
