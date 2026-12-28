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
import com.gbetton.ramonage.testing.MainLooperFlush
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CallbackRequestsEntryTest {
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
    private var toHandle = -1

    private fun receive(count: Int) = coEvery { repository.requests(any(), any()) } returns
        ApiResult.Success(CallbackRequests(sampleCallbackRequests.take(count), someHandled = false))

    private fun moveTo(state: Lifecycle.State) = compose.runOnIdle { app.lifecycle.currentState = state }

    /** Waits for [count]: Compose does not know that a new state is on its way to the screen. */
    private fun assertToHandle(count: Int) = compose.waitUntil("$count to handle") { toHandle == count }

    @Test
    fun `counts the requests when the app opens, comes back to the foreground, and once one is handled`() {
        val requests = CallbackRequestsViewModel(repository)
        coEvery { repository.markHandled("r1") } returns ApiResult.Success(Unit)
        receive(1)
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides app) {
                RefreshWhenShown(mockk(relaxed = true), mockk(relaxed = true), requests)
                toHandle = requests.tab().toHandle
            }
        }
        assertToHandle(0)

        moveTo(Lifecycle.State.RESUMED)
        assertToHandle(1)

        moveTo(Lifecycle.State.CREATED)
        receive(3)
        moveTo(Lifecycle.State.RESUMED)
        assertToHandle(3)

        compose.runOnIdle { requests.markHandled("r1") }
        assertToHandle(2)
    }
}
