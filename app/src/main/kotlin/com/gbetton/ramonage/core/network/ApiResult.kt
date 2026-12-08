package com.gbetton.ramonage.core.network

import kotlinx.serialization.SerializationException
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

    /** The back end answered with an HTTP error status. */
    data class Http(val code: Int) : ApiError

    /** The back end answered with a body that does not match the API contract. */
    data object InvalidResponse : ApiError
}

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
        !response.isSuccessful -> ApiResult.Failure(ApiError.Http(response.code()))
        body == null -> ApiResult.Failure(ApiError.InvalidResponse)
        else -> ApiResult.Success(body)
    }
} catch (_: IOException) {
    ApiResult.Failure(ApiError.Network)
} catch (_: SerializationException) {
    ApiResult.Failure(ApiError.InvalidResponse)
}
