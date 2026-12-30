package com.gbetton.ramonage

import android.annotation.SuppressLint
import com.gbetton.ramonage.feature.phone.PhoneRepository
import com.gbetton.ramonage.feature.phone.RequestKind
import com.gbetton.ramonage.feature.phone.RequestNotifications
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking

/**
 * What Firebase Cloud Messaging tells the app, even closed: on a thread of Firebase, which keeps the process alive
 * until the end of each call.
 */
// Lint wants onNewToken(), of the registration tokens that Google deprecated: onRegistered() replaces it.
@SuppressLint("MissingFirebaseInstanceTokenRefresh")
class PhoneMessagingService : FirebaseMessagingService() {
    private val phone: PhoneRepository get() = (application as RamonageApplication).container.phoneRepository

    override fun onRegistered(installationId: String) = runBlocking { phone.onRegistered(installationId) }

    override fun onMessageReceived(message: RemoteMessage) {
        val kind = RequestKind.of(message.data["kind"]) ?: return
        // A message sent just before the sign-out may come after it.
        if (runBlocking { phone.isSignedIn() }) RequestNotifications(this).show(kind)
    }
}
