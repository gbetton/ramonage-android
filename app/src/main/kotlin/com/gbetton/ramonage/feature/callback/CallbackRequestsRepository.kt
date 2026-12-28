package com.gbetton.ramonage.feature.callback

import com.gbetton.ramonage.api.CallbackApi
import com.gbetton.ramonage.api.model.CallbackRequestChange
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.api.model.ReceivedCallbackRequest
import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.apiCallWithoutContent
import com.gbetton.ramonage.core.network.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.OffsetDateTime

/**
 * What a visitor of the public site gave to be called back.
 *
 * @param inserts the insert types, in the order of the web app; empty when the visitor gave none.
 * @param town as typed by the visitor.
 */
data class CallbackRequest(
    val id: String,
    val firstName: String,
    val lastName: String,
    val phone: String,
    val town: String,
    val services: List<ServiceKind>,
    val inserts: List<InsertType>,
    val sentAt: OffsetDateTime,
)

/**
 * The callback requests that the app shows.
 *
 * @param toHandle those to handle, the oldest first.
 * @param someHandled whether there are others, already handled.
 */
data class CallbackRequests(val toHandle: List<CallbackRequest>, val someHandled: Boolean)

/** Reads the callback requests, and marks them as handled, through the back end. */
class CallbackRequestsRepository(
    private val api: CallbackApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The requests to handle, in the order of the back end, as on the web. */
    suspend fun requests(): ApiResult<CallbackRequests> = withContext(ioDispatcher) {
        apiCall { api.listCallbackRequests() }.map { received ->
            val (toHandle, handled) = received.partition { it.handledAt == null }
            CallbackRequests(toHandle.map { it.toRequest() }, someHandled = handled.isNotEmpty())
        }
    }

    /** Marks the request [id] as handled: it is no longer among the [requests] to handle, here and on the web. */
    suspend fun markHandled(id: String): ApiResult<Unit> = withContext(ioDispatcher) {
        apiCallWithoutContent { api.changeCallbackRequest(id, CallbackRequestChange(handled = true)) }
    }
}

private fun ReceivedCallbackRequest.toRequest() = CallbackRequest(
    id = id,
    firstName = firstName,
    lastName = lastName,
    phone = phone,
    town = town,
    services = services,
    inserts = inserts.sortedBy { it.ordinal },
    sentAt = OffsetDateTime.parse(sentAt),
)
