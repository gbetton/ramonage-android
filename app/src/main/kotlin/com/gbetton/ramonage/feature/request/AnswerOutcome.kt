package com.gbetton.ramonage.feature.request

import com.gbetton.ramonage.api.model.AppointmentRequestConflict
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.httpCode
import com.gbetton.ramonage.feature.appointments.AppointmentStart

/** What came of an answer to the request [requestId], of the customer [name]. */
data class AnswerOutcome(val requestId: String, val name: String, val result: AnswerResult)

/** What came of an answer to a request. */
sealed interface AnswerResult {
    /** The slot was accepted: the [appointment] is made. */
    data class Accepted(val appointment: AppointmentStart) : AnswerResult

    /** Another appointment took the slot meanwhile, or it has started: nothing was changed. */
    data object SlotTaken : AnswerResult

    /** The request was answered or cancelled meanwhile: nothing was changed. */
    data object NotWaiting : AnswerResult

    /** The answer could not be saved. */
    data class Failed(val error: ApiError) : AnswerResult

    /** Whether the answer was saved. */
    val done: Boolean
        get() = this is Accepted

    /** Whether the request no longer waits for an answer. */
    val closed: Boolean
        get() = done || this is NotWaiting
}

/** What came of an answer that the back end replied to, [accepted] once saved, told as on the web. */
internal fun <T> ApiResult<T>.toAnswerResult(accepted: (T) -> AnswerResult): AnswerResult = when (this) {
    is ApiResult.Success -> accepted(value)

    is ApiResult.Failure ->
        when {
            error.httpCode == CONFLICT ->
                if (error.reason == AppointmentRequestConflict.Code.SLOT_TAKEN.value) {
                    AnswerResult.SlotTaken
                } else {
                    AnswerResult.NotWaiting
                }

            // The request is deleted with its customer.
            error.httpCode == NOT_FOUND -> AnswerResult.NotWaiting

            else -> AnswerResult.Failed(error)
        }
}

private val ApiError.reason: String?
    get() = (this as? ApiError.Http)?.reason

private const val NOT_FOUND = 404
private const val CONFLICT = 409
