package com.gbetton.ramonage.feature.status

import com.gbetton.ramonage.api.StatusApi
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The back end, when it answers. */
data class BackendStatus(val version: String)

/** Asks the back end whether it is running, off the main thread. */
class StatusRepository(private val api: StatusApi, private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO) {
    suspend fun backendStatus(): ApiResult<BackendStatus> = withContext(ioDispatcher) {
        apiCall { api.getStatus() }.map { BackendStatus(version = it.version) }
    }
}
