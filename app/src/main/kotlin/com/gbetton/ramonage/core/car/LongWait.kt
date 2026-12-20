package com.gbetton.ramonage.core.car

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest

/**
 * Whether what is waited for takes more than [afterMs], long enough to say that the server is waking up; false again
 * as soon as the wait ends.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class) // transformLatest, whose behavior is stable.
internal fun Flow<Boolean>.longWait(afterMs: Long): Flow<Boolean> = distinctUntilChanged().transformLatest { waiting ->
    emit(false)
    if (waiting) {
        delay(afterMs)
        emit(true)
    }
}
