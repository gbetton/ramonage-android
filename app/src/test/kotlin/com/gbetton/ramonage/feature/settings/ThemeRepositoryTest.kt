package com.gbetton.ramonage.feature.settings

import com.gbetton.ramonage.core.session.EncryptedFile
import com.gbetton.ramonage.core.ui.theme.AppTheme
import com.gbetton.ramonage.testing.TestCookieCipher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ThemeRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { folder.root.resolve("themes") }
    private val cipher = TestCookieCipher()

    /** As after a restart of the app: nothing but the file is kept. */
    private fun TestScope.repository() =
        ThemeRepository(EncryptedFile(file, cipher), StandardTestDispatcher(testScheduler))

    @Test
    fun `is dark until the administrator chooses`() = runTest {
        assertEquals(AppTheme.DARK, repository().theme(ALEX))
    }

    @Test
    fun `keeps the theme of each administrator across launches`() = runTest {
        repository().keep(ALEX, AppTheme.LIGHT)
        repository().keep(CHARLIE, AppTheme.DARK)

        assertEquals(AppTheme.LIGHT, repository().theme(ALEX))
        assertEquals(AppTheme.DARK, repository().theme(CHARLIE))
    }

    @Test
    fun `replaces a former choice`() = runTest {
        repository().keep(ALEX, AppTheme.LIGHT)
        repository().keep(ALEX, AppTheme.DARK)

        assertEquals(AppTheme.DARK, repository().theme(ALEX))
    }

    @Test
    fun `never keeps the addresses in clear`() = runTest {
        repository().keep(ALEX, AppTheme.LIGHT)

        assertFalse(file.readBytes().decodeToString().contains(ALEX))
    }

    @Test
    fun `is dark when the file cannot be read, and can be chosen again`() = runTest {
        EncryptedFile(file, cipher).write("not themes")
        assertEquals(AppTheme.DARK, repository().theme(ALEX))

        repository().keep(ALEX, AppTheme.LIGHT)
        assertEquals(AppTheme.LIGHT, repository().theme(ALEX))
    }

    private companion object {
        const val ALEX = "alex@example.com"
        const val CHARLIE = "charlie@example.com"
    }
}
