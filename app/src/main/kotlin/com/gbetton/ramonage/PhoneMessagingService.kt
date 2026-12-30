package com.gbetton.ramonage

import android.annotation.SuppressLint
import com.google.firebase.messaging.FirebaseMessagingService
import kotlinx.coroutines.runBlocking

/**
 * What Firebase Cloud Messaging tells the app, even closed: on a thread of Firebase, which keeps the process alive
 * until the end of each call.
 */
// Lint wants onNewToken(), of the registration tokens that Google deprecated: onRegistered() replaces it.
@SuppressLint("MissingFirebaseInstanceTokenRefresh")
class PhoneMessagingService : FirebaseMessagingService() {
    override fun onRegistered(installationId: String) = runBlocking {
        (application as RamonageApplication).container.phoneRepository.onRegistered(installationId)
    }
}
