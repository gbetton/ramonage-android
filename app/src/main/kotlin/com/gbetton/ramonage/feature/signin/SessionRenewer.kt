package com.gbetton.ramonage.feature.signin

import com.gbetton.ramonage.api.InstanceApi
import com.gbetton.ramonage.api.SignInApi
import com.gbetton.ramonage.api.model.GoogleCodeSignIn
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.Renewal
import com.gbetton.ramonage.core.network.SessionRenewal
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.httpCode
import com.gbetton.ramonage.core.session.SessionCookieJar
import kotlinx.coroutines.runBlocking

/**
 * Signs [lastAdmin] in again with a server code of their Google account.
 *
 * @param instanceApi and [signInApi] of an HTTP client of their own, without the renewal: the requests that wait for
 *   the renewal may hold every connection of the other.
 */
class SessionRenewer(
    private val instanceApi: InstanceApi,
    private val signInApi: SignInApi,
    private val codes: GoogleServerCodes,
    private val lastAdmin: LastAdmin,
    private val cookies: SessionCookieJar,
) : SessionRenewal {
    override fun renew(): Renewal {
        val admin = lastAdmin.read() ?: return Renewal.REFUSED
        return when (val code = codes.request(admin.email)) {
            is GoogleServerCode.Received -> signIn(code.code)
            GoogleServerCode.Refused -> Renewal.REFUSED
            GoogleServerCode.Unreachable -> Renewal.UNREACHABLE
        }
    }

    private fun signIn(code: String): Renewal = runBlocking {
        // For the CSRF token of a new session, as SignInRepository does.
        val instance = apiCall { instanceApi.getInstance() }
        if (instance is ApiResult.Failure) return@runBlocking Renewal.UNREACHABLE
        when (val result = apiCall { signInApi.signInWithGoogleCode(GoogleCodeSignIn(code)) }) {
            is ApiResult.Failure -> if (result.error.httpCode in REFUSALS) Renewal.REFUSED else Renewal.UNREACHABLE

            is ApiResult.Success ->
                if (lastAdmin.read() == null) {
                    // Signed out meanwhile: the new session must not bring them back.
                    cookies.clear()
                    Renewal.REFUSED
                } else {
                    Renewal.RENEWED
                }
        }
    }

    private companion object {
        /** The code is not valid, or the account is no longer an administrator. */
        val REFUSALS = setOf(401, 403)
    }
}
