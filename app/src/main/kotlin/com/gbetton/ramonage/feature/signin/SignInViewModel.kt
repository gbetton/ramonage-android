package com.gbetton.ramonage.feature.signin

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.phone.PhoneRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Why the last sign-in failed. */
sealed interface SignInError {
    /** @param account the refused Google account, when Google gave its address. */
    data class AccessDenied(val account: String?) : SignInError

    /** The device has no Google account. */
    data object NoGoogleAccount : SignInError

    /** Google gave no ID token, or the back end found it not valid. */
    data object GoogleFailed : SignInError

    data object NotConfigured : SignInError

    /** The back end no longer knows the session, after its 30 minutes without request or a restart. */
    data object SessionExpired : SignInError

    data class Server(val error: ApiError) : SignInError
}

sealed interface SessionState {
    /** Looking for the administrator last signed in, on the device: for a moment. */
    data object Checking : SessionState

    data class SignedOut(val error: SignInError? = null) : SessionState

    data object SigningIn : SessionState

    data class SignedIn(val admin: SignedInAdmin) : SessionState
}

data class SignInUiState(val instance: Instance? = null, val session: SessionState = SessionState.Checking)

/**
 * Signs the administrator in with Google, and opens the app for them again at the next launches. While they are signed
 * in, the back end tells their [phone] about the new requests.
 */
class SignInViewModel(
    private val repository: SignInRepository,
    private val phone: PhoneRepository,
    private val googleAccounts: GoogleAccounts,
) : ViewModel() {
    private val state = MutableStateFlow(SignInUiState())
    val uiState: StateFlow<SignInUiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            val admin = repository.lastAdmin()
            setSession(if (admin == null) SessionState.SignedOut() else SessionState.SignedIn(admin))
        }
    }

    /**
     * Asks Google for an ID token, in the scope of the caller: the screen, whose activity shows the account picker.
     * Neither the activity nor the request outlives the screen, so a rotation never keeps a destroyed activity.
     */
    suspend fun requestGoogleIdToken(activity: Context): GoogleIdToken = googleAccounts.requestIdToken(activity)

    /** Signs in to the back end with the ID token Google gave, or says why there is none. */
    fun onGoogleIdToken(token: GoogleIdToken) {
        if (state.value.session == SessionState.SigningIn) return
        when (token) {
            is GoogleIdToken.Received -> {
                setSession(SessionState.SigningIn)
                viewModelScope.launch { setSession(signInToBackEnd(token)) }
            }

            GoogleIdToken.Cancelled -> setSession(SessionState.SignedOut())

            GoogleIdToken.NoAccount -> setSession(SessionState.SignedOut(SignInError.NoGoogleAccount))

            GoogleIdToken.Failed -> setSession(SessionState.SignedOut(SignInError.GoogleFailed))

            GoogleIdToken.NotConfigured -> setSession(SessionState.SignedOut(SignInError.NotConfigured))
        }
    }

    /** Back to the sign-in, when a screen finds that the back end no longer knows the session. */
    fun onSessionExpired() {
        viewModelScope.launch {
            repository.forgetSession()
            phone.unregister()
            setSession(SessionState.SignedOut(SignInError.SessionExpired))
        }
    }

    fun signOut() {
        viewModelScope.launch {
            // While the session is still open: the back end only removes the phone of the one signed in.
            phone.remove()
            repository.signOut()
            phone.unregister()
            setSession(SessionState.SignedOut())
        }
    }

    private suspend fun signInToBackEnd(token: GoogleIdToken.Received): SessionState =
        when (val result = repository.signIn(token.idToken)) {
            is SignInResult.SignedIn -> SessionState.SignedIn(result.admin)

            SignInResult.NotAdmin -> SessionState.SignedOut(SignInError.AccessDenied(token.email))

            is SignInResult.Failed ->
                SessionState.SignedOut(
                    if ((result.error as? ApiError.Http)?.code == UNAUTHORIZED) {
                        SignInError.GoogleFailed
                    } else {
                        SignInError.Server(result.error)
                    },
                )
        }

    private fun setSession(session: SessionState) {
        state.update { it.copy(session = session) }
        if (session is SessionState.SignedIn) viewModelScope.launch { phone.register() }
        // Only the sign-in shows the instance: the app opened for the last administrator does not wait for it.
        if (session is SessionState.SignedOut && state.value.instance == null) loadInstance()
    }

    private fun loadInstance() {
        viewModelScope.launch {
            val instance = (repository.instance() as? ApiResult.Success)?.value
            state.update { it.copy(instance = instance) }
        }
    }

    companion object {
        private const val UNAUTHORIZED = 401

        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    SignInViewModel(container.signInRepository, container.phoneRepository, container.googleAccounts)
                }
            }
    }
}
