package com.gbetton.ramonage

import android.app.Application

/** Holds the [AppContainer] of the process, created on first use. */
class RamonageApplication : Application() {
    val container: AppContainer by lazy { AppContainer(BuildConfig.BACKEND_URL) }
}
