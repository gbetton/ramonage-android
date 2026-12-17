package com.gbetton.ramonage.feature.signin

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/** What came of asking Google for an ID token. */
sealed interface GoogleIdToken {
    /** @param email the address of the chosen account, when Google gives it, to name it if the back end refuses it. */
    data class Received(val idToken: String, val email: String?) : GoogleIdToken

    /** The administrator closed Google's account picker. */
    data object Cancelled : GoogleIdToken

    /** The device has no Google account to pick. */
    data object NoAccount : GoogleIdToken

    /** Google gave no token: no network, wrong OAuth client... */
    data object Failed : GoogleIdToken

    /** The build has no OAuth client ID (`ramonage.googleClientId.<instance>`). */
    data object NotConfigured : GoogleIdToken
}

/** Asks Google, on the device, for an ID token of the account the administrator picks. */
fun interface GoogleAccounts {
    /** @param activity the activity that shows Google's account picker. */
    suspend fun requestIdToken(activity: Context): GoogleIdToken
}

/**
 * Credential Manager's "Sign in with Google", which opens Google's account picker.
 *
 * @param serverClientId the back end's OAuth client ID, the audience of the ID token.
 */
class CredentialManagerGoogleAccounts(private val serverClientId: String) : GoogleAccounts {
    override suspend fun requestIdToken(activity: Context): GoogleIdToken {
        if (serverClientId.isEmpty()) return GoogleIdToken.NotConfigured
        val request =
            GetCredentialRequest
                .Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId).build())
                .build()
        return try {
            val credential = CredentialManager.create(activity).getCredential(activity, request).credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleIdToken.Received(idToken = google.idToken, email = google.email)
            } else {
                GoogleIdToken.Failed
            }
        } catch (e: GetCredentialCancellationException) {
            // Also how Google reports an OAuth client it does not know (no "Android" client for this package and
            // signing certificate): the log tells it apart from a closed picker.
            logFailure(e)
            GoogleIdToken.Cancelled
        } catch (e: NoCredentialException) {
            logFailure(e)
            GoogleIdToken.NoAccount
        } catch (e: GetCredentialException) {
            logFailure(e)
            GoogleIdToken.Failed
        } catch (e: GoogleIdTokenParsingException) {
            Log.w(TAG, "Google gave an ID token that cannot be read", e)
            GoogleIdToken.Failed
        }
    }

    // Credential Manager's type and message hold no account nor token, unlike the credential.
    private fun logFailure(e: GetCredentialException) {
        Log.w(TAG, "Google gave no ID token: ${e.type}: ${e.errorMessage}")
    }

    private companion object {
        const val TAG = "GoogleSignIn"
    }
}
