package com.gbetton.ramonage.core.session

import androidx.core.util.AtomicFile
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException

/** A text kept in [file], encrypted by [cipher]: never in clear, even when it cannot be encrypted. */
class EncryptedFile(file: File, private val cipher: CookieCipher) {
    private val file = AtomicFile(file)

    /** The text kept, null when there is none, or when it cannot be read back (another key, a damaged file). */
    fun read(): String? = try {
        if (file.baseFile.exists()) cipher.decrypt(file.readFully()).decodeToString() else null
    } catch (_: IOException) {
        null
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: ProviderException) {
        // How the Android Keystore reports some of its failures, outside GeneralSecurityException.
        null
    }

    /** Keeps [text], or nothing when it cannot be encrypted or written (Keystore unavailable, disk full). */
    fun write(text: String) {
        try {
            val encrypted = cipher.encrypt(text.encodeToByteArray())
            val stream = file.startWrite()
            try {
                stream.write(encrypted)
                file.finishWrite(stream)
            } catch (e: IOException) {
                file.failWrite(stream)
                throw e
            }
        } catch (_: IOException) {
            delete()
        } catch (_: GeneralSecurityException) {
            delete()
        } catch (_: ProviderException) {
            // How the Android Keystore reports some of its failures, outside GeneralSecurityException.
            delete()
        }
    }

    fun delete() = file.delete()
}
