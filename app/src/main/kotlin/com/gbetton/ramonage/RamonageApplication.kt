package com.gbetton.ramonage

import android.app.Application
import com.gbetton.ramonage.core.session.KeystoreCookieCipher
import com.gbetton.ramonage.core.session.SessionCookieJar
import com.gbetton.ramonage.feature.update.PackageAppInstaller
import java.io.File

/** Holds the [AppContainer] of the process, created on first use. */
class RamonageApplication : Application() {
    val container: AppContainer by lazy {
        // In the files that are never backed up: the session belongs to this device only.
        val cookies = SessionCookieJar(File(noBackupFilesDir, "session-cookies"), KeystoreCookieCipher())
        AppContainer(BuildConfig.BACKEND_URL, cookies, PackageAppInstaller(this))
    }
}
