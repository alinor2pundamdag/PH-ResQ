package com.phresq.vanguard.data.core

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Phase 6: serialized writes to prevent DB lock contention / ANRs under chaos. */
class ConcurrencyGuard {
    private val mutex = Mutex()

    suspend fun <T> write(block: suspend () -> T): T = mutex.withLock { block() }

    val isLocked: Boolean get() = mutex.isLocked
}
