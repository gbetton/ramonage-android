package com.gbetton.ramonage.feature.signin

import com.gbetton.ramonage.core.session.EncryptedFile
import com.gbetton.ramonage.testing.TestCookieCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LastAdminTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { folder.root.resolve("last-admin") }
    private val cipher = TestCookieCipher()

    private fun lastAdmin() = LastAdmin(EncryptedFile(file, cipher))

    @Test
    fun `finds the administrator again at the next launch, never kept in clear`() {
        val admin = SignedInAdmin("admin@example.com", "Alex Bernard")
        assertNull(lastAdmin().read())

        lastAdmin().keep(admin)

        assertEquals(admin, lastAdmin().read())
        assertFalse(file.readBytes().decodeToString().contains("admin@example.com"))
    }

    @Test
    fun `forgets the administrator`() {
        lastAdmin().keep(SignedInAdmin("admin@example.com", null))

        lastAdmin().forget()

        assertNull(lastAdmin().read())
    }

    @Test
    fun `ignores a file it cannot read`() {
        EncryptedFile(file, cipher).write("not an administrator")
        assertNull(lastAdmin().read())

        EncryptedFile(file, TestCookieCipher()).write("{}")
        assertNull(lastAdmin().read())
    }
}
