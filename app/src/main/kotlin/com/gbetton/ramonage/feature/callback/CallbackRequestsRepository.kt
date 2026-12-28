package com.gbetton.ramonage.feature.callback

import com.gbetton.ramonage.api.CallbackApi
import com.gbetton.ramonage.api.model.CallbackRequestChange
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.api.model.ReceivedCallbackRequest
import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.core.network.ApiError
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
 * @param toHandle those to handle, the oldest first, as far as they are loaded.
 * @param someHandled whether there are others, already handled.
 * @param toHandleCount how many are to handle in all, loaded or not.
 * @param pageSize how many requests a page of the back end holds.
 */
data class CallbackRequests(
    val toHandle: List<CallbackRequest>,
    val someHandled: Boolean,
    val toHandleCount: Int = toHandle.size,
    val pageSize: Int = 10,
) {
    /** Whether some requests to handle are not loaded yet. */
    val hasMore: Boolean
        get() = toHandle.size < toHandleCount

    /** These requests once [id] is handled. */
    fun handled(id: String): CallbackRequests {
        val left = toHandle.filterNot { it.id == id }
        return copy(toHandle = left, someHandled = true, toHandleCount = toHandleCount - (toHandle.size - left.size))
    }

    /** These requests followed by those of [page] that they do not have yet. */
    internal fun with(page: CallbackRequests): CallbackRequests {
        val known = toHandle.mapTo(mutableSetOf()) { it.id }
        return page.copy(toHandle = toHandle + page.toHandle.filterNot { it.id in known })
    }

    companion object {
        /** Before the first page. */
        val NONE = CallbackRequests(emptyList(), someHandled = false)
    }
}

/** Reads the callback requests page by page, and marks them as handled, through the back end. */
class CallbackRequestsRepository(
    private val api: CallbackApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * The requests to handle, in the order of the back end, as on the web: those of [after], then the next pages until
     * [atLeast] requests are loaded, or all of them.
     *
     * The back end cuts its pages out of the requests still to handle, so that the pages move when one is handled. The
     * next page is thus found from how many are loaded, not from how many pages were; and when requests were sent or
     * handled elsewhere meanwhile, all are loaded again from the first one.
     */
    suspend fun requests(
        atLeast: Int = 1,
        after: CallbackRequests = CallbackRequests.NONE,
    ): ApiResult<CallbackRequests> = load(atLeast, after, mayStartOver = true)

    private suspend fun load(
        atLeast: Int,
        loaded: CallbackRequests,
        mayStartOver: Boolean,
    ): ApiResult<CallbackRequests> {
        val page =
            when (val result = page(loaded.toHandle.size / loaded.pageSize + 1)) {
                is ApiResult.Failure -> return result
                is ApiResult.Success -> result.value
            }
        val joined = loaded.with(page)
        val added = joined.toHandle.size > loaded.toHandle.size
        val moved = loaded.toHandle.isNotEmpty() && (page.toHandleCount != loaded.toHandleCount || !added)
        return when {
            moved && mayStartOver -> load(atLeast, CallbackRequests.NONE, mayStartOver = false)

            // The back end counts requests that it does not give: asking again would never end.
            joined.hasMore && !added -> ApiResult.Failure(ApiError.InvalidResponse)

            joined.hasMore && joined.toHandle.size < atLeast -> load(atLeast, joined, mayStartOver)

            else -> ApiResult.Success(joined)
        }
    }

    /** The requests to handle of the page [number], from 1; the handled ones come after them. */
    private suspend fun page(number: Int): ApiResult<CallbackRequests> = withContext(ioDispatcher) {
        apiCall { api.getCallbackRequestPage(number) }.map { page ->
            CallbackRequests(
                toHandle = page.requests.filter { it.handledAt == null }.map { it.toRequest() },
                someHandled = page.total > page.toHandle,
                toHandleCount = page.toHandle,
                pageSize = page.pageSize,
            )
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
