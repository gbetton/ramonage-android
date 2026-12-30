package com.gbetton.ramonage.feature.phone

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import com.gbetton.ramonage.MainActivity
import com.gbetton.ramonage.R
import java.io.File
import java.io.IOException

/** The notifications of the new requests, in a channel for each kind, which the user can turn off in Android. */
class RequestNotifications(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** Kept once the permission was asked for, whatever the answer. */
    private val asked = File(context.noBackupFilesDir, "notifications-asked")

    /** At each start of the app: Android keeps what the user chose for the channels it already has. */
    fun createChannels() {
        manager.createNotificationChannelGroup(
            NotificationChannelGroup(GROUP, context.getString(R.string.notifications_group)),
        )
        manager.createNotificationChannels(
            RequestKind.entries.map { kind ->
                // High: shown at once over the other apps, as the message of the back end is urgent.
                NotificationChannel(kind.value, context.getString(kind.label), NotificationManager.IMPORTANCE_HIGH)
                    .apply {
                        group = GROUP
                        description = context.getString(kind.description)
                    }
            },
        )
    }

    /**
     * Tells about a new request of this [kind], in place of the last one if it is still shown: the back end may send
     * the same message twice, and nothing in it tells so. Android shows nothing without the permission.
     */
    fun show(kind: RequestKind) {
        val notification =
            Notification
                .Builder(context, kind.value)
                .setSmallIcon(R.drawable.ic_logo)
                .setColor(context.getColor(R.color.ember))
                .setContentTitle(context.getString(kind.title))
                .setContentIntent(opening(kind))
                .setAutoCancel(true)
                // Also in full on a locked phone: it says nothing about the customer.
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .build()
        manager.notify(kind.value, NOTIFICATION_ID, notification)
    }

    /** Whether the new requests of this [kind] are shown: neither the app nor the channel is turned off. */
    fun enabled(kind: RequestKind): Boolean = manager.areNotificationsEnabled() &&
        manager.getNotificationChannelGroup(GROUP)?.isBlocked != true &&
        manager.getNotificationChannel(kind.value)?.importance != NotificationManager.IMPORTANCE_NONE

    /** Opens the settings of Android for this [kind], or for the whole app when all is turned off there. */
    fun settings(kind: RequestKind): Intent = if (manager.areNotificationsEnabled()) {
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_CHANNEL_ID, kind.value)
    } else {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    }.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    /** Whether to ask for the permission now: only the first time, then the settings of the app lead to Android's. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun toAsk(): Boolean {
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
        return granted != PackageManager.PERMISSION_GRANTED &&
            try {
                asked.createNewFile()
            } catch (_: IOException) {
                // Better never asked than at each launch.
                false
            }
    }

    private fun opening(kind: RequestKind): PendingIntent {
        val intent =
            Intent(context, MainActivity::class.java)
                // Android tells two pending intents apart by their action, not by their extras.
                .setAction(kind.value)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val GROUP = "requests"

        /** The same for both kinds, told apart by their tag. */
        const val NOTIFICATION_ID = 1
    }
}
