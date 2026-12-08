package com.gbetton.ramonage.core.session

import androidx.core.util.AtomicFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException

/**
 * Keeps the cookies of the back end (the session and the CSRF token) across launches of the app, encrypted in
 * [file]. Session cookies are kept too: the session then lasts as long as the back end keeps it. Cookies that cannot
 * be read back (another key, a damaged file) are dropped: the administrator signs in again.
 */
class SessionCookieJar(
    file: File,
    private val cipher: CookieCipher,
    private val now: () -> Long = System::currentTimeMillis,
) : CookieJar {
    private val file = AtomicFile(file)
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

    /** Whether the cookie named [name] is kept. */
    @Synchronized
    fun hasCookie(name: String): Boolean = loaded().any { it.name == name }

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
        if (!file.baseFile.exists()) {
            emptyList()
        } else {
            val json = cipher.decrypt(file.readFully()).decodeToString()
            Json.decodeFromString<List<StoredCookie>>(json).map { it.toCookie() }
        }
    } catch (_: IOException) {
        emptyList()
    } catch (_: GeneralSecurityException) {
        emptyList()
    } catch (_: ProviderException) {
        // How the Android Keystore reports some of its failures, outside GeneralSecurityException.
        emptyList()
    } catch (_: SerializationException) {
        emptyList()
    } catch (_: IllegalArgumentException) {
        // A stored cookie that OkHttp no longer accepts.
        emptyList()
    }

    /**
     * Writes the cookies, or forgets the file when they cannot be encrypted or written (Keystore unavailable, disk
     * full): the session then lasts until the app stops, and is never kept in clear.
     */
    private fun write(cookies: List<Cookie>) {
        if (cookies.isEmpty()) {
            file.delete()
            return
        }
        try {
            val json = Json.encodeToString(cookies.map { StoredCookie.of(it) })
            val encrypted = cipher.encrypt(json.encodeToByteArray())
            val stream = file.startWrite()
            try {
                stream.write(encrypted)
                file.finishWrite(stream)
            } catch (e: IOException) {
                file.failWrite(stream)
                throw e
            }
        } catch (_: IOException) {
            file.delete()
        } catch (_: GeneralSecurityException) {
            file.delete()
        } catch (_: ProviderException) {
            // How the Android Keystore reports some of its failures, outside GeneralSecurityException.
            file.delete()
        }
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
