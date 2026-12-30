package com.gbetton.ramonage.feature.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.gbetton.ramonage.feature.phone.RequestKind
import com.gbetton.ramonage.feature.phone.RequestNotifications
import com.gbetton.ramonage.feature.settings.NotificationsChoice

/** Asks once, after the first sign-in, for the permission to show the notifications, which Android 13 requires. */
@Composable
internal fun AskToNotify() {
    // Nothing to do with the answer: Android shows the notifications or not.
    val question = rememberLauncherForActivityResult(RequestPermission()) {}
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && RequestNotifications(context).toAsk()) {
            question.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** The notifications as set in Android, read again each time the app comes back from there. */
@Composable
internal fun rememberNotificationsChoice(): NotificationsChoice {
    val context = LocalContext.current
    val notifications = remember(context) { RequestNotifications(context) }
    var enabled by remember { mutableStateOf(emptySet<RequestKind>()) }
    LifecycleResumeEffect(notifications) {
        enabled = RequestKind.entries.filter(notifications::enabled).toSet()
        onPauseOrDispose {}
    }
    return NotificationsChoice(enabled) { context.startActivity(notifications.settings(it)) }
}
