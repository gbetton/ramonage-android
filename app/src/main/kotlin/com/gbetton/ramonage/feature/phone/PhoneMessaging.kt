package com.gbetton.ramonage.feature.phone

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging

/** Registers this phone for the messages of the back end. */
interface PhoneMessaging {
    /** Asks for the registration; its installation ID comes later, each time, to [PhoneRepository.onRegistered]. */
    fun register()

    /** Ends the registration: no message comes any more, even if the back end still sends some. */
    fun unregister()
}

/** Firebase Cloud Messaging; does nothing in a build without a Firebase project. */
class FirebasePhoneMessaging(private val context: Context) : PhoneMessaging {
    private val messaging: FirebaseMessaging?
        get() = if (FirebaseApp.getApps(context).isEmpty()) null else FirebaseMessaging.getInstance()

    // A failure, such as no network, is made up for at the next launch, which registers again.
    override fun register() {
        messaging?.register()
    }

    override fun unregister() {
        messaging?.unregister()
    }
}
