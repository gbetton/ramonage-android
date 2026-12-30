package com.gbetton.ramonage.feature.phone

import com.gbetton.ramonage.api.PhonesApi
import com.gbetton.ramonage.core.network.ApiClient
import com.gbetton.ramonage.core.session.EncryptedFile
import com.gbetton.ramonage.feature.signin.LastAdmin
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import com.gbetton.ramonage.testing.TestCookieCipher
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The repository with the real HTTP client, against a fake back end. */
class PhoneRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private val messaging = mockk<PhoneMessaging>(relaxUnitFun = true)
    private lateinit var installation: EncryptedFile
    private lateinit var lastAdmin: LastAdmin

    @Before
    fun setUp() {
        server.start()
        installation = EncryptedFile(folder.root.resolve("installation"), TestCookieCipher())
        lastAdmin = LastAdmin(EncryptedFile(folder.root.resolve("last-admin"), TestCookieCipher()))
        lastAdmin.keep(SignedInAdmin("admin@example.com", null))
    }

    @After
    fun tearDown() = server.close()

    private fun TestScope.repository(): PhoneRepository {
        val api = ApiClient.create(server.url("/").toString()).create(PhonesApi::class.java)
        return PhoneRepository(api, api, messaging, installation, lastAdmin, StandardTestDispatcher(testScheduler))
    }

    private fun enqueue(code: Int) = server.enqueue(MockResponse.Builder().code(code).build())

    @Test
    fun `gives the phone to the back end each time it is registered`() = runTest {
        enqueue(204)
        enqueue(204)
        val repository = repository()

        repository.register()
        verify { messaging.register() }
        repeat(2) { repository.onRegistered("made-up-id") }

        repeat(2) {
            val request = server.takeRequest()
            assertEquals("/api/phones", request.url.encodedPath)
            assertEquals("""{"installationId":"made-up-id"}""", request.body?.utf8())
        }
    }

    @Test
    fun `gives nothing when nobody is signed in`() = runTest {
        lastAdmin.forget()

        repository().onRegistered("made-up-id")

        assertEquals(0, server.requestCount)
        assertNull(installation.read())
    }

    @Test
    fun `removes the phone, then ends its registration`() = runTest {
        enqueue(204)
        enqueue(204)
        val repository = repository()
        repository.onRegistered("made-up-id")
        server.takeRequest()

        repository.remove()

        val request = server.takeRequest()
        assertEquals("/api/phones/removal", request.url.encodedPath)
        assertEquals("""{"installationId":"made-up-id"}""", request.body?.utf8())
        verify(exactly = 0) { messaging.unregister() }

        repository.unregister()
        verify { messaging.unregister() }
        assertNull(installation.read())
    }

    @Test
    fun `ends the registration even when the back end cannot be reached`() = runTest {
        installation.write("made-up-id")
        server.close()
        val repository = repository()

        repository.remove()
        repository.unregister()

        verify { messaging.unregister() }
        assertNull(installation.read())
    }

    @Test
    fun `does not bring the phone back during the sign-out, but does at the next sign-in`() = runTest {
        enqueue(204)
        val repository = repository()
        repository.remove()

        repository.onRegistered("made-up-id")
        assertEquals(0, server.requestCount)

        repository.register()
        repository.onRegistered("made-up-id")
        assertEquals("/api/phones", server.takeRequest().url.encodedPath)
    }
}
