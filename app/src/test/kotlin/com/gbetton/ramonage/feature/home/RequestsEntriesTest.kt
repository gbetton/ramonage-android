package com.gbetton.ramonage.feature.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.callback.CallbackRequests
import com.gbetton.ramonage.feature.callback.CallbackRequestsRepository
import com.gbetton.ramonage.feature.callback.CallbackRequestsViewModel
import com.gbetton.ramonage.feature.callback.sampleCallbackRequests
import com.gbetton.ramonage.feature.request.AppointmentRequestsRepository
import com.gbetton.ramonage.feature.request.AppointmentRequestsViewModel
import com.gbetton.ramonage.feature.request.sampleAppointmentRequests
import com.gbetton.ramonage.testing.MainLooperFlush
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RequestsEntriesTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val app =
        object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
    private val repository = mockk<CallbackRequestsRepository>()
    private val appointmentsRepository = mockk<AppointmentRequestsRepository>()
    private var toHandle = -1
    private var toAnswer = -1

    /** The back end now gives [callbacks] callback requests and [appointments] appointment requests. */
    private fun receive(callbacks: Int, appointments: Int) {
        coEvery { repository.requests(any(), any()) } returns
            ApiResult.Success(CallbackRequests(sampleCallbackRequests.take(callbacks), someHandled = false))
        coEvery { appointmentsRepository.waiting() } returns
            ApiResult.Success(sampleAppointmentRequests.take(appointments))
    }

    private fun moveTo(state: Lifecycle.State) = compose.runOnIdle { app.lifecycle.currentState = state }

    /** Waits for the numbers: Compose does not know that a new state is on its way to the screen. */
    private fun assertWaiting(callbacks: Int, appointments: Int) =
        compose.waitUntil("$callbacks to handle, $appointments to answer") {
            toHandle == callbacks && toAnswer == appointments
        }

    @Test
    fun `counts the requests when the app opens, comes back to the foreground, and once one is handled`() {
        val requests =
            RequestsViewModels(
                AppointmentRequestsViewModel(appointmentsRepository),
                CallbackRequestsViewModel(repository),
            )
        coEvery { repository.markHandled("r1") } returns ApiResult.Success(Unit)
        receive(callbacks = 1, appointments = 2)
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides app) {
                RefreshWhenShown(mockk(relaxed = true), mockk(relaxed = true), requests)
                val tabs = requests.tabs()
                toHandle = tabs.callbacks.toHandle
                toAnswer = tabs.appointments.toHandle
            }
        }
        assertWaiting(callbacks = 0, appointments = 0)

        moveTo(Lifecycle.State.RESUMED)
        assertWaiting(callbacks = 1, appointments = 2)

        moveTo(Lifecycle.State.CREATED)
        receive(callbacks = 3, appointments = 1)
        moveTo(Lifecycle.State.RESUMED)
        assertWaiting(callbacks = 3, appointments = 1)

        compose.runOnIdle { requests.callbacks.markHandled("r1") }
        assertWaiting(callbacks = 2, appointments = 1)

        compose.runOnIdle { requests.clear() }
        assertWaiting(callbacks = 0, appointments = 0)
    }
}
