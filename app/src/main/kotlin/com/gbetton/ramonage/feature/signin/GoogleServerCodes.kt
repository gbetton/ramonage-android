package com.gbetton.ramonage.feature.signin

import android.accounts.Account
import android.content.Context
import android.util.Log
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** What came of asking Google for a one-time server code. */
sealed interface GoogleServerCode {
    data class Received(val code: String) : GoogleServerCode

    /** Google gives none without the user: the account left the device, or withdrew its agreement. */
    data object Refused : GoogleServerCode

    data object Unreachable : GoogleServerCode
}

/** Asks Google, without showing anything, for a code that the back end exchanges for the identity of an account. */
fun interface GoogleServerCodes {
    /** @param email the Google account of the device to ask for. Blocks until Google answers. */
    fun request(email: String): GoogleServerCode
}

/**
 * Google's AuthorizationClient, which takes the account to ask for, unlike Credential Manager. Its panel is never
 * shown: an account that needs it signs in again with the button.
 *
 * @param serverClientId the back end's OAuth client ID, which alone can exchange the code.
 */
class AuthorizationServerCodes(private val context: Context, private val serverClientId: String) : GoogleServerCodes {
    override fun request(email: String): GoogleServerCode {
        if (serverClientId.isEmpty()) return GoogleServerCode.Refused
        val request =
            AuthorizationRequest
                .builder()
                .setRequestedScopes(listOf("openid", "email", "profile").map(::Scope))
                // Never with forceCodeForRefreshToken: Google keeps a limited number of refresh tokens, and would drop
                // the one the back end uses for the contacts.
                .requestOfflineAccess(serverClientId)
                .setAccount(Account(email, GOOGLE_ACCOUNT))
                .build()
        return try {
            val authorize = Identity.getAuthorizationClient(context).authorize(request)
            val result = Tasks.await(authorize, TIMEOUT_SECONDS, TimeUnit.SECONDS)
            val code = result.serverAuthCode
            if (result.hasResolution() || code == null) refused("needs the user") else GoogleServerCode.Received(code)
        } catch (e: ExecutionException) {
            val status = (e.cause as? ApiException)?.statusCode
            if (status in NEEDS_USER) refused("status $status") else unreachable("status $status", e)
        } catch (e: TimeoutException) {
            unreachable("no answer", e)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            unreachable("interrupted", e)
        }
    }

    // Neither the account nor the code is ever logged.
    private fun refused(why: String): GoogleServerCode {
        Log.w(TAG, "Google gave no server code: $why")
        return GoogleServerCode.Refused
    }

    private fun unreachable(why: String, e: Exception): GoogleServerCode {
        Log.w(TAG, "Google could not be asked for a server code: $why, ${e.javaClass.simpleName}")
        return GoogleServerCode.Unreachable
    }

    private companion object {
        const val TAG = "GoogleSignIn"
        const val GOOGLE_ACCOUNT = "com.google"
        const val TIMEOUT_SECONDS = 20L

        /** Any other failure may pass: it does not send the administrator back to the sign-in. */
        val NEEDS_USER =
            setOf(
                CommonStatusCodes.SIGN_IN_REQUIRED,
                CommonStatusCodes.INVALID_ACCOUNT,
                CommonStatusCodes.RESOLUTION_REQUIRED,
                CommonStatusCodes.DEVELOPER_ERROR,
                CommonStatusCodes.CANCELED,
            )
    }
}
