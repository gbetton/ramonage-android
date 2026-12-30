package com.gbetton.ramonage.feature.phone

import com.gbetton.ramonage.api.PhonesApi
import com.gbetton.ramonage.api.model.Phone
import com.gbetton.ramonage.core.network.apiCallWithoutContent
import com.gbetton.ramonage.core.session.EncryptedFile
import com.gbetton.ramonage.feature.signin.LastAdmin
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Has the back end tell this phone about the new requests, while an administrator is signed in.
 *
 * @param phonesApi opens a lost session again, as the app may start after a long time.
 * @param signOutPhonesApi does not: a session is not opened to be closed at once.
 * @param installation keeps the installation ID that the back end was given, to have it removed.
 */
class PhoneRepository(
    private val phonesApi: PhonesApi,
    private val signOutPhonesApi: PhonesApi,
    private val messaging: PhoneMessaging,
    private val installation: EncryptedFile,
    private val lastAdmin: LastAdmin,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** One change at a time: a registration that ends during the sign-out must not bring the phone back. */
    private val changes = Mutex()
    private var leaving = false

    /** Registers the phone, at each launch and each sign-in; [onRegistered] then gives it to the back end. */
    suspend fun register() = withContext(ioDispatcher) {
        changes.withLock { leaving = false }
        messaging.register()
    }

    /**
     * Gives the phone to the back end, by its [installationId], even when it is the one already given: the back end may
     * have removed it. A failure is made up for at the next launch.
     */
    suspend fun onRegistered(installationId: String): Unit = withContext(ioDispatcher) {
        changes.withLock {
            if (!leaving && lastAdmin.read() != null) {
                installation.write(installationId)
                apiCallWithoutContent { phonesApi.registerPhone(Phone(installationId)) }
            }
        }
    }

    /** Whether the messages of the back end are for someone. */
    suspend fun isSignedIn(): Boolean = withContext(ioDispatcher) { lastAdmin.read() != null }

    /** Has the back end forget the phone, before the sign-out closes the session. */
    suspend fun remove(): Unit = withContext(ioDispatcher) {
        changes.withLock {
            leaving = true
            installation.read()?.let { id -> apiCallWithoutContent { signOutPhonesApi.removePhone(Phone(id)) } }
        }
    }

    /** Ends the registration of the phone once signed out, whatever the back end knows. */
    suspend fun unregister() = withContext(ioDispatcher) {
        changes.withLock {
            leaving = true
            installation.delete()
        }
        messaging.unregister()
    }
}
