package com.gbetton.ramonage.feature.signin

import com.gbetton.ramonage.core.session.EncryptedFile
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The administrator last signed in, kept encrypted across launches until the sign-out: the app opens for them. */
class LastAdmin(private val file: EncryptedFile) {
    fun read(): SignedInAdmin? = try {
        file.read()?.let { Json.decodeFromString<SignedInAdmin>(it) }
    } catch (_: SerializationException) {
        null
    }

    fun keep(admin: SignedInAdmin) = file.write(Json.encodeToString(admin))

    fun forget() = file.delete()
}
