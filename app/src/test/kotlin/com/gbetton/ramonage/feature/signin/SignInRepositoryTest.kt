package com.gbetton.ramonage.feature.signin

import com.gbetton.ramonage.api.InstanceApi
import com.gbetton.ramonage.api.SessionApi
import com.gbetton.ramonage.api.SignInApi
import com.gbetton.ramonage.api.SignOutApi
import com.gbetton.ramonage.core.network.ApiClient
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.XsrfInterceptor
import com.gbetton.ramonage.core.session.SessionCookieJar
import com.gbetton.ramonage.testing.TestCookieCipher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The repository with the real HTTP client, against a fake back end. */
class SignInRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private lateinit var cookies: SessionCookieJar

    @Before
    fun setUp() {
        server.start()
        cookies = SessionCookieJar(folder.root.resolve("cookies"), TestCookieCipher())
    }

    @After
    fun tearDown() = server.close()

    private fun TestScope.repository(): SignInRepository {
        val retrofit = ApiClient.create(server.url("/").toString(), cookies)
        return SignInRepository(
            instanceApi = retrofit.create(InstanceApi::class.java),
            sessionApi = retrofit.create(SessionApi::class.java),
            signInApi = retrofit.create(SignInApi::class.java),
            signOutApi = retrofit.create(SignOutApi::class.java),
            cookies = cookies,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
    }

    private fun json(
        body: String,
        code: Int = 200,
        cookie: String? = null,
        cookies: List<String> = listOfNotNull(cookie),
    ) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .apply { cookies.forEach { addHeader("Set-Cookie", "$it; Path=/") } }
        .body(body)
        .build()

    private val admin = """{"email":"admin@example.com","name":"Alex Bernard"}"""

    @Test
    fun `gives the instance`() = runTest {
        server.enqueue(json("""{"id":"test"}"""))

        assertEquals(ApiResult.Success(Instance.TEST), repository().instance())
    }

    @Test
    fun `gives the production instance`() = runTest {
        server.enqueue(json("""{"id":"production"}"""))

        assertEquals(ApiResult.Success(Instance.PRODUCTION), repository().instance())
    }

    @Test
    fun `is signed out without asking the back end when no cookie is kept`() = runTest {
        assertEquals(SessionCheck.SignedOut, repository().checkSession())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `signs in, keeps the session and finds it again`() = runTest {
        server.enqueue(json("""{"id":"test"}""", cookie = "XSRF-TOKEN=token-1"))
        server.enqueue(json(admin, cookie = "SESSION=session-1"))
        server.enqueue(json(admin))
        val repository = repository()

        val result = repository.signIn("made.up.token")

        assertEquals(SignInResult.SignedIn(SignedInAdmin("admin@example.com", "Alex Bernard")), result)
        server.takeRequest()
        val signIn = server.takeRequest()
        assertEquals("/api/sign-in/google", signIn.url.encodedPath)
        assertEquals("token-1", signIn.headers[XsrfInterceptor.HEADER])
        assertEquals("""{"idToken":"made.up.token"}""", signIn.body?.utf8())

        assertEquals(
            SessionCheck.SignedIn(SignedInAdmin("admin@example.com", "Alex Bernard")),
            repository.checkSession(),
        )
        assertTrue(server.takeRequest().headers["Cookie"]!!.contains("SESSION=session-1"))
    }

    @Test
    fun `asks for a fresh CSRF token before signing in, even when one is kept`() = runTest {
        // The token and the session kept, which the back end has forgotten since.
        server.enqueue(json("""{"id":"test"}""", cookies = listOf("SESSION=old", "XSRF-TOKEN=old")))
        server.enqueue(json("""{"id":"test"}""", cookies = listOf("SESSION=new", "XSRF-TOKEN=new")))
        server.enqueue(json(admin))
        val repository = repository()
        repository.instance()
        server.takeRequest()

        repository.signIn("made.up.token")

        assertEquals("/api/instance", server.takeRequest().url.encodedPath)
        val signIn = server.takeRequest()
        assertEquals("new", signIn.headers[XsrfInterceptor.HEADER])
        assertTrue(signIn.headers["Cookie"]!!.contains("SESSION=new"))
    }

    @Test
    fun `does not sign in when the CSRF token cannot be asked`() = runTest {
        server.enqueue(MockResponse.Builder().code(503).build())

        assertEquals(SignInResult.Failed(ApiError.Http(503)), repository().signIn("made.up.token"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `refuses an account that is not an administrator`() = runTest {
        server.enqueue(json("""{"id":"test"}""", cookie = "XSRF-TOKEN=token-1"))
        server.enqueue(json("""{"code":"not_admin"}""", code = 403))

        assertEquals(SignInResult.NotAdmin, repository().signIn("made.up.token"))
    }

    @Test
    fun `reports a refusal without the not_admin code as a failure`() = runTest {
        server.enqueue(json("""{"id":"test"}""", cookie = "XSRF-TOKEN=token-1"))
        server.enqueue(MockResponse.Builder().code(403).build())

        assertEquals(SignInResult.Failed(ApiError.Http(403)), repository().signIn("made.up.token"))
    }

    @Test
    fun `reports an invalid token`() = runTest {
        server.enqueue(json("""{"id":"test"}""", cookie = "XSRF-TOKEN=token-1"))
        server.enqueue(MockResponse.Builder().code(401).build())

        assertEquals(SignInResult.Failed(ApiError.Http(401)), repository().signIn("made.up.token"))
    }

    @Test
    fun `forgets a session the back end no longer knows`() = runTest {
        server.enqueue(json("""{"id":"test"}""", cookie = "SESSION=old"))
        server.enqueue(MockResponse.Builder().code(401).build())
        val repository = repository()
        repository.instance()

        assertEquals(SessionCheck.SignedOut, repository.checkSession())
        assertFalse(cookies.hasCookies())
    }

    @Test
    fun `keeps the session when the back end cannot tell`() = runTest {
        server.enqueue(json("""{"id":"test"}""", cookie = "SESSION=kept"))
        server.enqueue(MockResponse.Builder().code(500).build())
        val repository = repository()
        repository.instance()

        assertEquals(SessionCheck.SignedOut, repository.checkSession())
        assertTrue(cookies.hasCookies())
    }

    @Test
    fun `signs out on the back end and forgets the session`() = runTest {
        server.enqueue(json("""{"id":"test"}""", cookie = "XSRF-TOKEN=token-1"))
        server.enqueue(MockResponse.Builder().code(204).build())
        val repository = repository()
        repository.instance()

        repository.signOut()

        server.takeRequest()
        val logout = server.takeRequest()
        assertEquals("/api/logout", logout.url.encodedPath)
        assertEquals("token-1", logout.headers[XsrfInterceptor.HEADER])
        assertFalse(cookies.hasCookies())
    }

    @Test
    fun `forgets the session even when the back end cannot be reached`() = runTest {
        server.enqueue(json("""{"id":"test"}""", cookie = "SESSION=kept"))
        val repository = repository()
        repository.instance()
        server.close()

        repository.signOut()

        assertFalse(cookies.hasCookies())
    }

    @Test
    fun `forgets the session the back end no longer knows, without asking it`() = runTest {
        server.enqueue(json("""{"id":"test"}""", cookie = "SESSION=kept"))
        val repository = repository()
        repository.instance()

        repository.forgetSession()

        assertFalse(cookies.hasCookies())
        assertEquals(1, server.requestCount)
    }
}
