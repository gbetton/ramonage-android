package com.gbetton.ramonage.core.session

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.io.File

/**
 * Keeps the cookies of the back end (the session and the CSRF token) across launches of the app, encrypted in
 * [file]. Session cookies are kept too: the session then lasts as long as the back end keeps it. Cookies that cannot
 * be read back (another key, a damaged file) are dropped: the administrator signs in again.
 */
class SessionCookieJar(file: File, cipher: CookieCipher, private val now: () -> Long = System::currentTimeMillis) :
    CookieJar {
    private val file = EncryptedFile(file, cipher)
    private var cookies: List<Cookie>? = null

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val kept = loaded().filterNot { old -> cookies.any { it.sameAs(old) } }
        update(kept + cookies)
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> = loaded().filter { it.matches(url) }

    /** Whether a cookie is kept, so that a session may still be open. */
    @Synchronized
    fun hasCookies(): Boolean = loaded().isNotEmpty()

    /** Forgets every cookie, after signing out or when the back end no longer knows the session. */
    @Synchronized
    fun clear() = update(emptyList())

    private fun loaded(): List<Cookie> {
        val current = cookies ?: read().also { cookies = it }
        val alive = current.filter { it.expiresAt > now() }
        if (alive.size != current.size) update(alive)
        return alive
    }

    private fun update(newCookies: List<Cookie>) {
        val alive = newCookies.filter { it.expiresAt > now() }
        cookies = alive
        write(alive)
    }

    private fun read(): List<Cookie> = try {
        file.read()?.let { json -> Json.decodeFromString<List<StoredCookie>>(json).map { it.toCookie() } }.orEmpty()
    } catch (_: SerializationException) {
        emptyList()
    } catch (_: IllegalArgumentException) {
        // A stored cookie that OkHttp no longer accepts.
        emptyList()
    }

    /** Writes the cookies; when they cannot be kept, the session lasts until the app stops. */
    private fun write(cookies: List<Cookie>) {
        if (cookies.isEmpty()) file.delete() else file.write(Json.encodeToString(cookies.map { StoredCookie.of(it) }))
    }

    private fun Cookie.sameAs(other: Cookie) = name == other.name && domain == other.domain && path == other.path
}

@Serializable
private data class StoredCookie(
    val name: String,
    val value: String,
    val expiresAt: Long,
    val domain: String,
    val path: String,
    val secure: Boolean,
    val httpOnly: Boolean,
    val hostOnly: Boolean,
) {
    fun toCookie(): Cookie = Cookie
        .Builder()
        .name(name)
        .value(value)
        .expiresAt(expiresAt)
        .path(path)
        .apply {
            if (hostOnly) hostOnlyDomain(domain) else domain(domain)
            if (secure) secure()
            if (httpOnly) httpOnly()
        }.build()

    companion object {
        fun of(cookie: Cookie) = StoredCookie(
            name = cookie.name,
            value = cookie.value,
            expiresAt = cookie.expiresAt,
            domain = cookie.domain,
            path = cookie.path,
            secure = cookie.secure,
            httpOnly = cookie.httpOnly,
            hostOnly = cookie.hostOnly,
        )
    }
}
