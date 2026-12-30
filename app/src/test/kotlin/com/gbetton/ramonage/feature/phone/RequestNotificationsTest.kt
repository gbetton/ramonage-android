package com.gbetton.ramonage.feature.phone

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class RequestNotificationsTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notifications = RequestNotifications(context)

    @Before
    fun setUp() = notifications.createChannels()

    private fun shown() = shadowOf(manager).allNotifications

    private fun Notification.title() = extras.getString(Notification.EXTRA_TITLE)

    @Test
    fun `knows the kinds of the messages, and no other`() {
        assertEquals(RequestKind.APPOINTMENT, RequestKind.of("appointment-request"))
        assertEquals(RequestKind.CALLBACK, RequestKind.of("callback-request"))
        assertEquals(null, RequestKind.of("something-new"))
        assertEquals(null, RequestKind.of(null))
    }

    @Test
    fun `shows a notification for each kind, which opens the app on its requests`() {
        RequestKind.entries.forEach(notifications::show)

        assertEquals(
            setOf("Nouvelle demande de RDV", "Nouvelle demande de rappel"),
            shown().map { it.title() }.toSet(),
        )
        val opened = shown().map { shadowOf(it.contentIntent).savedIntent }
        assertEquals(RequestKind.entries.map { it.value }.toSet(), opened.map { it.action }.toSet())
        assertTrue(opened.all { it.component?.className == MainActivity::class.java.name })
    }

    @Test
    fun `replaces the notification of the same kind`() {
        repeat(2) { notifications.show(RequestKind.CALLBACK) }

        assertEquals(1, shown().size)
        assertEquals(RequestKind.CALLBACK.value, shown().single().channelId)
    }

    @Test
    fun `tells a kind turned off, and opens its settings`() {
        shadowOf(manager).setNotificationsEnabled(true)
        manager.getNotificationChannel(RequestKind.CALLBACK.value).importance = NotificationManager.IMPORTANCE_NONE

        assertTrue(notifications.enabled(RequestKind.APPOINTMENT))
        assertFalse(notifications.enabled(RequestKind.CALLBACK))
        val settings = notifications.settings(RequestKind.CALLBACK)
        assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, settings.action)
        assertEquals("callback-request", settings.getStringExtra(Settings.EXTRA_CHANNEL_ID))
    }

    @Test
    fun `opens the settings of the app when all is turned off`() {
        shadowOf(manager).setNotificationsEnabled(false)

        assertFalse(notifications.enabled(RequestKind.APPOINTMENT))
        assertEquals(
            Settings.ACTION_APP_NOTIFICATION_SETTINGS,
            notifications.settings(RequestKind.APPOINTMENT).action,
        )
    }

    @Test
    fun `asks for the permission once`() {
        assertTrue(notifications.toAsk())
        assertFalse(notifications.toAsk())
    }
}
