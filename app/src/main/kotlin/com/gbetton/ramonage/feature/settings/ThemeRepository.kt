package com.gbetton.ramonage.feature.settings

import com.gbetton.ramonage.core.session.EncryptedFile
import com.gbetton.ramonage.core.ui.theme.AppTheme
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * The theme each administrator chose on this device, by e-mail address. It outlives the sign-out, and is encrypted as
 * it names them.
 */
class ThemeRepository(private val file: EncryptedFile, private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO) {
    // One at a time, in the order asked: the last choice is the one kept.
    private val mutex = Mutex()

    /** The theme chosen by the administrator [email]; dark until they choose. */
    suspend fun theme(email: String): AppTheme = onFile { read()[email] ?: AppTheme.DARK }

    suspend fun keep(email: String, theme: AppTheme) = onFile {
        file.write(Json.encodeToString(read() + (email to theme)))
    }

    private suspend fun <T> onFile(block: () -> T): T = mutex.withLock { withContext(ioDispatcher) { block() } }

    private fun read(): Map<String, AppTheme> = try {
        file.read()?.let { Json.decodeFromString<Map<String, AppTheme>>(it) }.orEmpty()
    } catch (_: SerializationException) {
        emptyMap()
    }
}
