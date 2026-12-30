package com.gbetton.ramonage

import android.app.Application
import com.gbetton.ramonage.core.session.EncryptedFile
import com.gbetton.ramonage.core.session.KeystoreCookieCipher
import com.gbetton.ramonage.core.session.SessionCookieJar
import com.gbetton.ramonage.feature.phone.FirebasePhoneMessaging
import com.gbetton.ramonage.feature.phone.RequestNotifications
import com.gbetton.ramonage.feature.settings.ThemeRepository
import com.gbetton.ramonage.feature.signin.AuthorizationServerCodes
import com.gbetton.ramonage.feature.signin.LastAdmin
import com.gbetton.ramonage.feature.update.PackageAppInstaller
import java.io.File

/** Holds the [AppContainer] of the process, created on first use. */
class RamonageApplication : Application() {
    val container: AppContainer by lazy {
        val cipher = KeystoreCookieCipher()
        // In the files that are never backed up: the session belongs to this device only.
        val cookies = SessionCookieJar(File(noBackupFilesDir, "session-cookies"), cipher)
        val lastAdmin = LastAdmin(EncryptedFile(File(noBackupFilesDir, "last-admin"), cipher))
        val serverCodes = AuthorizationServerCodes(this, BuildConfig.GOOGLE_CLIENT_ID)
        val themes = ThemeRepository(EncryptedFile(File(noBackupFilesDir, "themes"), cipher))
        val installation = EncryptedFile(File(noBackupFilesDir, "installation"), cipher)
        AppContainer(
            BuildConfig.BACKEND_URL,
            KeptOnDevice(cookies, lastAdmin, themes, installation),
            serverCodes,
            PackageAppInstaller(this),
            FirebasePhoneMessaging(this),
        )
    }
    override fun onCreate() {
        super.onCreate()
        RequestNotifications(this).createChannels()
    }
}
