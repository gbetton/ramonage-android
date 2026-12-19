package com.gbetton.ramonage.feature.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import java.io.OutputStream
import kotlin.coroutines.resume

enum class InstallOutcome { INSTALLED, CANCELLED, FAILED }

/** Installs an APK over the app. */
interface AppInstaller {
    /**
     * Keeps the APK of [size] bytes that [copy] writes, ready to be installed, and returns its number; nothing is kept
     * when [copy] fails.
     */
    @Throws(IOException::class)
    suspend fun write(size: Long, copy: suspend (OutputStream) -> Unit): Int

    /** Has Android ask the user to confirm the installation of the APK [id], and tells what came of it. */
    suspend fun install(id: Int): InstallOutcome
}

/**
 * The package installer of Android. It asks the user to confirm, and first to allow this app to install others when it
 * is not yet; it refuses an APK that is not signed with the key of the app installed.
 */
class PackageAppInstaller(private val context: Context) : AppInstaller {
    private val installer = context.packageManager.packageInstaller

    override suspend fun write(size: Long, copy: suspend (OutputStream) -> Unit): Int {
        // Those the user never answered would pile up.
        installer.mySessions.forEach { installer.abandonSession(it.sessionId) }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(size)
        val id = installer.createSession(params)
        var written = false
        try {
            installer.openSession(id).use { session ->
                session.openWrite("ramonage.apk", 0, size).use { output ->
                    copy(output)
                    session.fsync(output)
                }
            }
            written = true
        } finally {
            if (!written) installer.abandonSession(id)
        }
        return id
    }

    override suspend fun install(id: Int): InstallOutcome = suspendCancellableCoroutine { continuation ->
        val action = "${context.packageName}.INSTALL_STATUS"
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != id) return
                    val status =
                        intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                    if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                        askUser(intent)
                        return
                    }
                    context.unregisterReceiver(this)
                    continuation.resume(
                        when (status) {
                            PackageInstaller.STATUS_SUCCESS -> InstallOutcome.INSTALLED
                            PackageInstaller.STATUS_FAILURE_ABORTED -> InstallOutcome.CANCELLED
                            else -> InstallOutcome.FAILED
                        },
                    )
                }
            }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(action),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        continuation.invokeOnCancellation { context.unregisterReceiver(receiver) }
        // Mutable: the installer adds the status to it.
        val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val status =
            PendingIntent.getBroadcast(
                context,
                id,
                Intent(action).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or mutable,
            )
        if (!commit(id, status)) {
            context.unregisterReceiver(receiver)
            continuation.resume(InstallOutcome.FAILED)
        }
    }

    /** Hands the APK [id] to Android, which answers to [status]; false when Android does not take it. */
    private fun commit(id: Int, status: PendingIntent): Boolean = try {
        installer.openSession(id).use { it.commit(status.intentSender) }
        true
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        // The session no longer exists.
        false
    }

    /** Shows the confirmation of Android that [status] holds. */
    private fun askUser(status: Intent) {
        IntentCompat
            .getParcelableExtra(status, Intent.EXTRA_INTENT, Intent::class.java)
            // Cleared: a confirmation left halfway, on the settings of Android, would show in place of this one.
            ?.let {
                context.startActivity(
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                )
            }
    }
}
