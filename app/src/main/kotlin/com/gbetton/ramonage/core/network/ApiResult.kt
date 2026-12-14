package com.gbetton.ramonage.core.network

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException

/** The outcome of a call to the back end: its value, or why it failed. */
sealed interface ApiResult<out T> {
    data class Success<out T>(val value: T) : ApiResult<T>

    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

/** Why a call to the back end failed. Holds no response body, which could contain personal data. */
sealed interface ApiError {
    /** The back end could not be reached: no network, wrong address, server stopped or too slow. */
    data object Network : ApiError

    /**
     * The back end answered with an HTTP error status.
     *
     * @param reason the error code the back end gives in a JSON body `{"code": ...}`, such as `not_admin`.
     */
    data class Http(val code: Int, val reason: String? = null) : ApiError

    /** The back end answered with a body that does not match the API contract. */
    data object InvalidResponse : ApiError
}

/** The HTTP status of the failure, if the back end answered. */
val ApiError.httpCode: Int?
    get() = (this as? ApiError.Http)?.code

/** Whether the back end no longer knows the session (401): the administrator must sign in again. */
val ApiError?.isSessionExpired: Boolean
    get() = this?.httpCode == UNAUTHORIZED

private const val UNAUTHORIZED = 401

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(value))
    is ApiResult.Failure -> this
}

/**
 * Runs a call of a generated API interface and turns its response, or its exception, into an [ApiResult].
 * Cancellation is not caught, so that coroutines stop as expected.
 */
suspend fun <T : Any> apiCall(call: suspend () -> Response<T>): ApiResult<T> = try {
    val response = call()
    val body = response.body()
    when {
        !response.isSuccessful -> ApiResult.Failure(ApiError.Http(response.code(), reason(response.errorBody())))
        body == null -> ApiResult.Failure(ApiError.InvalidResponse)
        else -> ApiResult.Success(body)
    }
} catch (_: IOException) {
    ApiResult.Failure(ApiError.Network)
} catch (_: SerializationException) {
    ApiResult.Failure(ApiError.InvalidResponse)
}

/** Runs a call whose success has no content, such as a deletion (204 No Content), and turns it into an [ApiResult]. */
suspend fun apiCallWithoutContent(call: suspend () -> Response<Unit>): ApiResult<Unit> = try {
    val response = call()
    if (response.isSuccessful) {
        ApiResult.Success(Unit)
    } else {
        ApiResult.Failure(ApiError.Http(response.code(), reason(response.errorBody())))
    }
} catch (_: IOException) {
    ApiResult.Failure(ApiError.Network)
}

/** The `code` of an error body, which names why the back end refused; anything else in the body is ignored. */
private fun reason(body: ResponseBody?): String? = try {
    val json = body?.string()?.takeIf { it.isNotBlank() } ?: return null
    ((Json.parseToJsonElement(json) as? JsonObject)?.get("code") as? JsonPrimitive)
        ?.takeIf { it.isString }
        ?.content
} catch (_: SerializationException) {
    null
} catch (_: IOException) {
    null
}
