package com.gbetton.ramonage.feature.update

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

// runCurrent and advanceUntilIdle are still experimental in kotlinx-coroutines-test.
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val repository = mockk<UpdatesRepository>()
    private val viewModel = UpdateViewModel(repository, "0.1.0.57")
    private val newer = update("0.1.0.60")

    private fun update(version: String) = AppUpdate(AppVersion.parse(version)!!, "https://example.com/apk", 9)

    @Test
    fun `announces only a newer version`() = runTest(main.dispatcher) {
        listOf(null, update("0.1.0.9"), update("0.1.0.57")).forEach {
            coEvery { repository.published() } returns ApiResult.Success(it)
            viewModel.check()
            runCurrent()
            assertEquals(UpdateUiState("0.1.0.57"), viewModel.uiState.value)
        }

        coEvery { repository.published() } returns ApiResult.Success(newer)
        viewModel.check()
        runCurrent()

        assertEquals(newer, viewModel.uiState.value.available)
    }

    @Test
    fun `announces nothing when GitHub does not answer`() = runTest(main.dispatcher) {
        coEvery { repository.published() } returns ApiResult.Failure(ApiError.Network)

        viewModel.check()
        viewModel.update()
        runCurrent()

        assertEquals(UpdateUiState("0.1.0.57"), viewModel.uiState.value)
    }

    @Test
    fun `downloads once, then asks again while the confirmation is left without an answer`() =
        runTest(main.dispatcher) {
            announce()
            coEvery { repository.download(newer, any()) } coAnswers {
                secondArg<(Int) -> Unit>()(45)
                delay(1)
                ApiResult.Success(7)
            }
            coEvery { repository.install(7) } coAnswers { awaitCancellation() }

            viewModel.update()
            runCurrent()
            assertEquals(45, viewModel.uiState.value.progress)
            viewModel.update()
            advanceUntilIdle()
            coVerify(exactly = 1) { repository.download(newer, any()) }
            assertEquals(UpdateUiState("0.1.0.57", newer), viewModel.uiState.value)

            viewModel.update()
            advanceUntilIdle()
            coVerify(exactly = 2) { repository.install(7) }
        }

    @Test
    fun `tells a failed download or installation, not a refused confirmation`() = runTest(main.dispatcher) {
        announce()
        coEvery { repository.download(newer, any()) } returns ApiResult.Failure(ApiError.Network)
        viewModel.update()
        runCurrent()
        assertEquals(UpdateUiState("0.1.0.57", newer, problem = UpdateProblem.DOWNLOAD), viewModel.uiState.value)

        coEvery { repository.download(newer, any()) } returns ApiResult.Success(7)
        coEvery { repository.install(7) } returns InstallOutcome.FAILED
        viewModel.update()
        runCurrent()
        assertEquals(UpdateProblem.INSTALL, viewModel.uiState.value.problem)

        coEvery { repository.install(7) } returns InstallOutcome.CANCELLED
        viewModel.update()
        runCurrent()
        assertNull(viewModel.uiState.value.problem)
    }

    private fun TestScope.announce() {
        coEvery { repository.published() } returns ApiResult.Success(newer)
        viewModel.check()
        runCurrent()
    }
}
