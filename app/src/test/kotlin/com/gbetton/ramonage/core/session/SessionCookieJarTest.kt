package com.gbetton.ramonage.core.session

import com.gbetton.ramonage.testing.TestCookieCipher
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SessionCookieJarTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val url = "http://localhost:8080/api/me".toHttpUrl()
    private val cipher = TestCookieCipher()
    private var now = 1_000L

    private fun jar() = SessionCookieJar(folder.root.resolve("cookies"), cipher) { now }

    private fun cookie(name: String, value: String, expiresAt: Long? = null) = Cookie
        .Builder()
        .name(name)
        .value(value)
        .hostOnlyDomain("localhost")
        .path("/")
        .httpOnly()
        .apply { expiresAt?.let(::expiresAt) }
        .build()

    @Test
    fun `keeps the session cookies across launches, encrypted`() {
        jar().saveFromResponse(url, listOf(cookie("SESSION", "secret-value")))

        assertEquals(listOf("secret-value"), jar().loadForRequest(url).map { it.value })
        assertFalse(folder.root.resolve("cookies").readText(Charsets.ISO_8859_1).contains("secret-value"))
    }

    @Test
    fun `replaces a cookie of the same name`() {
        val jar = jar()
        jar.saveFromResponse(url, listOf(cookie("SESSION", "old"), cookie("XSRF-TOKEN", "token")))
        jar.saveFromResponse(url, listOf(cookie("SESSION", "new")))

        assertEquals(setOf("new", "token"), jar.loadForRequest(url).map { it.value }.toSet())
    }

    @Test
    fun `tells whether a cookie is kept`() {
        val jar = jar()
        jar.saveFromResponse(url, listOf(cookie("SESSION", "value")))

        assertTrue(jar.hasCookie("SESSION"))
        assertFalse(jar.hasCookie("XSRF-TOKEN"))
    }

    @Test
    fun `gives the cookies only to their host`() {
        jar().saveFromResponse(url, listOf(cookie("SESSION", "value")))

        assertTrue(jar().loadForRequest("http://example.com/api/me".toHttpUrl()).isEmpty())
    }

    @Test
    fun `drops expired cookies`() {
        val jar = jar()
        jar.saveFromResponse(url, listOf(cookie("SESSION", "value", expiresAt = 2_000L)))
        now = 3_000L

        assertTrue(jar.loadForRequest(url).isEmpty())
        assertFalse(jar.hasCookies())
    }

    @Test
    fun `forgets every cookie on clear`() {
        val jar = jar()
        jar.saveFromResponse(url, listOf(cookie("SESSION", "value")))
        assertTrue(jar.hasCookies())

        jar.clear()

        assertFalse(jar.hasCookies())
        assertFalse(folder.root.resolve("cookies").exists())
        assertFalse(jar().hasCookies())
    }

    @Test
    fun `starts signed out when the cookies cannot be read back`() {
        jar().saveFromResponse(url, listOf(cookie("SESSION", "value")))

        val otherKey = SessionCookieJar(folder.root.resolve("cookies"), TestCookieCipher()) { now }

        assertFalse(otherKey.hasCookies())
    }

    @Test
    fun `keeps the session until the app stops when the cookies cannot be encrypted`() {
        val failing =
            object : CookieCipher by cipher {
                override fun encrypt(plain: ByteArray): ByteArray = throw java.security.ProviderException("Keystore")
            }
        val jar = SessionCookieJar(folder.root.resolve("cookies"), failing) { now }

        jar.saveFromResponse(url, listOf(cookie("SESSION", "value")))

        assertEquals(listOf("value"), jar.loadForRequest(url).map { it.value })
        assertFalse(folder.root.resolve("cookies").exists())
    }

    @Test
    fun `starts signed out when the Keystore fails`() {
        jar().saveFromResponse(url, listOf(cookie("SESSION", "value")))
        val failing =
            object : CookieCipher by cipher {
                override fun decrypt(encrypted: ByteArray): ByteArray =
                    throw java.security.ProviderException("Keystore")
            }

        assertFalse(SessionCookieJar(folder.root.resolve("cookies"), failing) { now }.hasCookies())
    }

    @Test
    fun `starts signed out with a damaged file`() {
        folder.root.resolve("cookies").writeBytes(ByteArray(40) { it.toByte() })

        assertFalse(jar().hasCookies())
    }
}
