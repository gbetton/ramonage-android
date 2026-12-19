package com.gbetton.ramonage.feature.signin

import com.gbetton.ramonage.api.InstanceApi
import com.gbetton.ramonage.api.SignInApi
import com.gbetton.ramonage.core.network.ApiClient
import com.gbetton.ramonage.core.network.Renewal
import com.gbetton.ramonage.core.network.XsrfInterceptor
import com.gbetton.ramonage.core.session.EncryptedFile
import com.gbetton.ramonage.core.session.SessionCookieJar
import com.gbetton.ramonage.testing.TestCookieCipher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The renewal with the real HTTP client, against a fake back end and a fake Google. */
class SessionRenewerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private val cookies by lazy { SessionCookieJar(folder.root.resolve("cookies"), TestCookieCipher()) }
    private val lastAdmin by lazy { LastAdmin(EncryptedFile(folder.root.resolve("last-admin"), TestCookieCipher())) }
    private val asked = mutableListOf<String>()
    private var code: GoogleServerCode = GoogleServerCode.Received("made-up-code")
    private var onCode = {}

    @Before
    fun setUp() {
        server.start()
        lastAdmin.keep(SignedInAdmin("admin@example.com", "Alex Bernard"))
    }

    @After
    fun tearDown() = server.close()

    private fun renew(): Renewal {
        val retrofit = ApiClient.create(server.url("/").toString(), cookies)
        val codes =
            GoogleServerCodes { email ->
                asked += email
                onCode()
                code
            }
        return SessionRenewer(
            retrofit.create(InstanceApi::class.java),
            retrofit.create(SignInApi::class.java),
            codes,
            lastAdmin,
            cookies,
        ).renew()
    }

    private fun answer(code: Int, body: String = "", cookie: String? = null) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .apply { cookie?.let { addHeader("Set-Cookie", "$it; Path=/") } }
            .body(body)
            .build(),
    )

    private fun instance() = answer(200, """{"id":"test"}""", "XSRF-TOKEN=fresh")

    @Test
    fun `signs the last administrator in again with a code of their account`() {
        instance()
        answer(200, """{"email":"admin@example.com"}""", "__session=new")

        assertEquals(Renewal.RENEWED, renew())

        assertEquals(listOf("admin@example.com"), asked)
        server.takeRequest()
        val signIn = server.takeRequest()
        assertEquals("/api/sign-in/google/code", signIn.url.encodedPath)
        assertEquals("""{"code":"made-up-code"}""", signIn.body?.utf8())
        assertEquals("fresh", signIn.headers[XsrfInterceptor.HEADER])
    }

    @Test
    fun `asks nobody when no administrator is remembered`() {
        lastAdmin.forget()

        assertEquals(Renewal.REFUSED, renew())
        assertEquals(emptyList<String>(), asked)
    }

    @Test
    fun `needs the button when Google or the back end refuses`() {
        code = GoogleServerCode.Refused
        assertEquals(Renewal.REFUSED, renew())

        code = GoogleServerCode.Received("made-up-code")
        listOf(401, 403).forEach {
            instance()
            answer(it)
            assertEquals(Renewal.REFUSED, renew())
        }
    }

    @Test
    fun `does not tell when Google or the back end cannot be reached`() {
        code = GoogleServerCode.Unreachable
        assertEquals(Renewal.UNREACHABLE, renew())

        code = GoogleServerCode.Received("made-up-code")
        answer(503)
        assertEquals(Renewal.UNREACHABLE, renew())
        instance()
        answer(503)
        assertEquals(Renewal.UNREACHABLE, renew())
    }

    @Test
    fun `does not bring back an administrator who signed out meanwhile`() {
        onCode = { lastAdmin.forget() }
        instance()
        answer(200, """{"email":"admin@example.com"}""", "__session=new")

        assertEquals(Renewal.REFUSED, renew())
        assertFalse(cookies.hasCookies())
    }
}
