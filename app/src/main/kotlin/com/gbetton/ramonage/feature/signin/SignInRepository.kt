package com.gbetton.ramonage.feature.signin

import com.gbetton.ramonage.api.InstanceApi
import com.gbetton.ramonage.api.SignInApi
import com.gbetton.ramonage.api.SignOutApi
import com.gbetton.ramonage.api.model.GoogleSignIn
import com.gbetton.ramonage.api.model.InstanceId
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.map
import com.gbetton.ramonage.core.session.SessionCookieJar
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** The administrator signed in. */
@Serializable
data class SignedInAdmin(val email: String, val name: String?)

/** The instance of the back end, shown so that nobody mistakes the test instance for production. */
enum class Instance { TEST, PRODUCTION }

/** What the back end answered to an ID token. */
sealed interface SignInResult {
    data class SignedIn(val admin: SignedInAdmin) : SignInResult

    /** The account is not an administrator of the instance, or Google has not verified its address. */
    data object NotAdmin : SignInResult

    data class Failed(val error: ApiError) : SignInResult
}

/** Signs in to the back end with a Google ID token; keeps the session in [cookies], its owner in [lastAdmin]. */
class SignInRepository(
    private val instanceApi: InstanceApi,
    private val signInApi: SignInApi,
    private val signOutApi: SignOutApi,
    private val cookies: SessionCookieJar,
    private val lastAdmin: LastAdmin,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The instance; its answer also gives the CSRF cookie that signing in needs. */
    suspend fun instance(): ApiResult<Instance> = withContext(ioDispatcher) {
        apiCall { instanceApi.getInstance() }.map {
            when (it.id) {
                InstanceId.TEST -> Instance.TEST
                InstanceId.PRODUCTION -> Instance.PRODUCTION
            }
        }
    }

    /**
     * The administrator last signed in, without asking the back end: its first answer tells whether the session is
     * still open.
     */
    suspend fun lastAdmin(): SignedInAdmin? = withContext(ioDispatcher) { lastAdmin.read() }

    suspend fun signIn(idToken: String): SignInResult = withContext(ioDispatcher) {
        // The back end refuses the request without the CSRF token of its session. The token kept may belong to a
        // session it no longer knows (expired, or crossed with another answer at launch): a fresh one is asked first.
        (instance() as? ApiResult.Failure)?.let { return@withContext SignInResult.Failed(it.error) }
        when (val result = apiCall { signInApi.signInWithGoogle(GoogleSignIn(idToken)) }) {
            is ApiResult.Success -> {
                val admin = SignedInAdmin(result.value.email, result.value.name)
                lastAdmin.keep(admin)
                SignInResult.SignedIn(admin)
            }

            is ApiResult.Failure -> {
                val error = result.error
                if (error is ApiError.Http && error.code == FORBIDDEN && error.reason == NOT_ADMIN) {
                    SignInResult.NotAdmin
                } else {
                    SignInResult.Failed(error)
                }
            }
        }
    }

    /** Closes the session on the back end if it can be reached, and forgets it on the device in any case. */
    suspend fun signOut() = withContext(ioDispatcher) {
        apiCall { signOutApi.logout() }
        forget()
    }

    /** Forgets the session on the device, once the back end no longer knows it. */
    suspend fun forgetSession() = withContext(ioDispatcher) { forget() }

    private fun forget() {
        cookies.clear()
        lastAdmin.forget()
    }

    private companion object {
        const val FORBIDDEN = 403
        const val NOT_ADMIN = "not_admin"
    }
}
