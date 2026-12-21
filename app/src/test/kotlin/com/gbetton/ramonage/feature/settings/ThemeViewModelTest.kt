package com.gbetton.ramonage.feature.settings

import com.gbetton.ramonage.core.ui.theme.AppTheme
import com.gbetton.ramonage.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

// advanceUntilIdle is still experimental in kotlinx-coroutines-test; it is the documented way to wait for coroutines.
@OptIn(ExperimentalCoroutinesApi::class)
class ThemeViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val repository =
        mockk<ThemeRepository> {
            coEvery { theme(ALEX) } returns AppTheme.LIGHT
            coEvery { theme(CHARLIE) } returns AppTheme.DARK
            coEvery { keep(any(), any()) } returns Unit
        }
    private val viewModel = ThemeViewModel(repository)

    @Test
    fun `reads the theme of the administrator signed in, then of the next one`() = runTest(main.dispatcher) {
        assertNull(viewModel.uiState.value)

        viewModel.open(ALEX)
        advanceUntilIdle()
        assertEquals(AdminTheme(ALEX, AppTheme.LIGHT), viewModel.uiState.value)

        viewModel.open(CHARLIE)
        advanceUntilIdle()
        assertEquals(AdminTheme(CHARLIE, AppTheme.DARK), viewModel.uiState.value)
    }

    @Test
    fun `shows the theme chosen at once, and keeps it for this administrator`() = runTest(main.dispatcher) {
        viewModel.open(CHARLIE)
        advanceUntilIdle()

        viewModel.choose(AppTheme.LIGHT)

        assertEquals(AdminTheme(CHARLIE, AppTheme.LIGHT), viewModel.uiState.value)
        advanceUntilIdle()
        coVerify(exactly = 1) { repository.keep(CHARLIE, AppTheme.LIGHT) }
    }

    @Test
    fun `ignores a choice while nobody is known`() = runTest(main.dispatcher) {
        viewModel.choose(AppTheme.LIGHT)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value)
        coVerify(exactly = 0) { repository.keep(any(), any()) }
    }

    private companion object {
        const val ALEX = "alex@example.com"
        const val CHARLIE = "charlie@example.com"
    }
}
