package com.gbetton.ramonage.feature.signin

import android.content.Context
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.phone.PhoneRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

// setMain and resetMain are still experimental in kotlinx-coroutines-test; they are the documented way to test
// code that runs on viewModelScope.
@OptIn(ExperimentalCoroutinesApi::class)
class SignInViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<SignInRepository>()
    private val phone = mockk<PhoneRepository>(relaxUnitFun = true)
    private val activity = mockk<Context>()
    private var token: GoogleIdToken = GoogleIdToken.Received("made.up.token", "admin@example.com")
    private val admin = SignedInAdmin("admin@example.com", "Alex Bernard")

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { repository.instance() } returns ApiResult.Success(Instance.TEST)
        coEvery { repository.lastAdmin() } returns null
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel() = SignInViewModel(repository, phone) { token }.also { advanceUntilIdle() }

    private suspend fun TestScope.signIn(): SessionState {
        val viewModel = viewModel()
        viewModel.onGoogleIdToken(viewModel.requestGoogleIdToken(activity))
        advanceUntilIdle()
        return viewModel.uiState.value.session
    }

    @Test
    fun `shows the instance and the sign-in when nobody was signed in`() = runTest(dispatcher) {
        val viewModel = SignInViewModel(repository, phone) { token }
        assertEquals(SessionState.Checking, viewModel.uiState.value.session)

        advanceUntilIdle()

        assertEquals(SignInUiState(Instance.TEST, SessionState.SignedOut()), viewModel.uiState.value)
    }

    @Test
    fun `opens for the last administrator without asking the back end`() = runTest(dispatcher) {
        coEvery { repository.lastAdmin() } returns admin

        assertEquals(SessionState.SignedIn(admin), viewModel().uiState.value.session)
        coVerify(exactly = 0) { repository.instance() }
    }

    @Test
    fun `shows no instance when the back end cannot be reached`() = runTest(dispatcher) {
        coEvery { repository.instance() } returns ApiResult.Failure(ApiError.Network)

        assertEquals(null, viewModel().uiState.value.instance)
    }

    @Test
    fun `signs in with the Google ID token`() = runTest(dispatcher) {
        coEvery { repository.signIn("made.up.token") } returns SignInResult.SignedIn(admin)

        assertEquals(SessionState.SignedIn(admin), signIn())
        coVerify(exactly = 1) { phone.register() }
    }

    @Test
    fun `names the refused account`() = runTest(dispatcher) {
        coEvery { repository.signIn(any()) } returns SignInResult.NotAdmin

        assertEquals(SessionState.SignedOut(SignInError.AccessDenied("admin@example.com")), signIn())
        coVerify(exactly = 0) { phone.register() }
    }

    @Test
    fun `reports a token the back end finds not valid as a Google failure`() = runTest(dispatcher) {
        coEvery { repository.signIn(any()) } returns SignInResult.Failed(ApiError.Http(401))

        assertEquals(SessionState.SignedOut(SignInError.GoogleFailed), signIn())
    }

    @Test
    fun `reports a server failure`() = runTest(dispatcher) {
        coEvery { repository.signIn(any()) } returns SignInResult.Failed(ApiError.Network)

        assertEquals(SessionState.SignedOut(SignInError.Server(ApiError.Network)), signIn())
    }

    @Test
    fun `stays signed out without error when the picker is closed`() = runTest(dispatcher) {
        token = GoogleIdToken.Cancelled

        assertEquals(SessionState.SignedOut(), signIn())
    }

    @Test
    fun `reports a Google failure`() = runTest(dispatcher) {
        token = GoogleIdToken.Failed

        assertEquals(SessionState.SignedOut(SignInError.GoogleFailed), signIn())
    }

    @Test
    fun `reports a device without Google account`() = runTest(dispatcher) {
        token = GoogleIdToken.NoAccount

        assertEquals(SessionState.SignedOut(SignInError.NoGoogleAccount), signIn())
    }

    @Test
    fun `reports a build without OAuth client`() = runTest(dispatcher) {
        token = GoogleIdToken.NotConfigured

        assertEquals(SessionState.SignedOut(SignInError.NotConfigured), signIn())
    }

    @Test
    fun `ignores a second sign-in while the first runs`() = runTest(dispatcher) {
        coEvery { repository.signIn(any()) } returns SignInResult.SignedIn(admin)
        val viewModel = viewModel()

        viewModel.onGoogleIdToken(token)
        assertEquals(SessionState.SigningIn, viewModel.uiState.value.session)
        viewModel.onGoogleIdToken(token)
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.signIn(any()) }
    }

    @Test
    fun `signs out`() = runTest(dispatcher) {
        coEvery { repository.lastAdmin() } returns admin
        coEvery { repository.signOut() } returns Unit
        val viewModel = viewModel()

        viewModel.signOut()
        advanceUntilIdle()

        assertEquals(SessionState.SignedOut(), viewModel.uiState.value.session)
        // The back end only removes the phone while the session is open.
        coVerifyOrder {
            phone.register()
            phone.remove()
            repository.signOut()
            phone.unregister()
        }
    }

    @Test
    fun `goes back to the sign-in when the session has expired`() = runTest(dispatcher) {
        coEvery { repository.lastAdmin() } returns admin
        coEvery { repository.forgetSession() } returns Unit
        val viewModel = viewModel()

        viewModel.onSessionExpired()
        advanceUntilIdle()

        assertEquals(
            SignInUiState(Instance.TEST, SessionState.SignedOut(SignInError.SessionExpired)),
            viewModel.uiState.value,
        )
        coVerify { repository.forgetSession() }
        coVerify { phone.unregister() }
        coVerify(exactly = 0) { phone.remove() }
    }
}
