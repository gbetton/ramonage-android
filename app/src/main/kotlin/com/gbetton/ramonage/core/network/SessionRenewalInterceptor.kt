package com.gbetton.ramonage.core.network

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

enum class Renewal {
    RENEWED,

    /** The administrator has to sign in again. */
    REFUSED,

    /** Google or the back end did not answer: nothing says that the administrator may not come in. */
    UNREACHABLE,
}

/** Opens a new session on the back end for the administrator last signed in, without asking them anything. */
fun interface SessionRenewal {
    /** Blocks until it is known: called from the threads of OkHttp. */
    fun renew(): Renewal
}

/**
 * Opens a new session when the back end no longer knows the one of a request, then sends the request again: the screens
 * never see it. Without a session, the back end answers 401 to a reading, but 403 to a change, whose CSRF token went
 * with the session; it did nothing in both cases. To place before [XsrfInterceptor], which gives the new CSRF token.
 */
class SessionRenewalInterceptor(private val renewal: SessionRenewal) : Interceptor {
    private val lock = Any()

    @Volatile
    private var renewals = 0

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val before = renewals
        val response = chain.proceed(request)
        if (!request.lostItsSession(response)) return response
        return when (renewOnce(before)) {
            Renewal.RENEWED -> {
                response.close()
                chain.proceed(request)
            }

            Renewal.REFUSED -> response

            Renewal.UNREACHABLE -> {
                response.close()
                throw IOException("The session could not be opened again")
            }
        }
    }

    /** Requests sent together lose their session together: the first one renews it for all. */
    private fun renewOnce(before: Int): Renewal = synchronized(lock) {
        if (renewals != before) return Renewal.RENEWED
        renewal.renew().also { if (it == Renewal.RENEWED) renewals++ }
    }

    private fun Request.lostItsSession(response: Response) = when {
        url.encodedPath.endsWith(SIGN_OUT) -> false
        response.code == UNAUTHORIZED -> true
        else -> response.code == FORBIDDEN && method != "GET"
    }

    private companion object {
        const val SIGN_OUT = "/logout"
        const val UNAUTHORIZED = 401
        const val FORBIDDEN = 403
    }
}
